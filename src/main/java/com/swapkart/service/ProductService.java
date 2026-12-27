package com.swapkart.service;

import com.swapkart.config.AppProperties;
import com.swapkart.dto.PageResponse;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.dto.product.ProductSaveRequest;
import com.swapkart.entity.Category;
import com.swapkart.entity.Product;
import com.swapkart.entity.ProductImage;
import com.swapkart.entity.User;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.ProductImageRepository;
import com.swapkart.repository.ProductRepository;
import com.swapkart.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CategoryService categoryService;
    private final UserService userService;
    private final ImageStorageService imageStorageService;
    private final DtoMapper dtoMapper;
    private final AppProperties appProperties;

    @Transactional
    public ProductDto createProduct(Long ownerId, ProductSaveRequest req, List<MultipartFile> images) {
        User owner = userService.getEntityById(ownerId);
        Category category = categoryService.getEntityById(req.getCategoryId());
        Category preferredCategory = req.getPreferredCategoryId() != null
                ? categoryService.getEntityById(req.getPreferredCategoryId())
                : null;

        ProductStatus status = req.getStatus() == ProductStatus.INACTIVE ? ProductStatus.INACTIVE : ProductStatus.AVAILABLE;
        Product product = Product.builder()
                .owner(owner)
                .category(category)
                .preferredCategory(preferredCategory)
                .name(req.getName().trim())
                .description(req.getDescription().trim())
                .estimatedValue(req.getEstimatedValue())
                .condition(req.getCondition())
                .preferredExchangeItems(trimToNull(req.getPreferredExchangeItems()))
                .locationName(trimToNull(req.getLocationName()) != null ? req.getLocationName().trim() : owner.getLocationName())
                .city(trimToNull(req.getCity()) != null ? req.getCity().trim() : owner.getCity())
                .state(trimToNull(req.getState()) != null ? req.getState().trim() : owner.getState())
                .latitude(req.getLatitude() != null ? req.getLatitude() : owner.getLatitude())
                .longitude(req.getLongitude() != null ? req.getLongitude() : owner.getLongitude())
                .status(status)
                .build();

        product = productRepository.save(product);
        attachImages(product, images, true);
        product = productRepository.findDetailedById(product.getId()).orElse(product);
        return dtoMapper.toProductDto(product, owner.getLatitude(), owner.getLongitude());
    }

    @Transactional
    public ProductDto updateProduct(Long productId, Long requesterId, boolean isAdmin, ProductSaveRequest req, List<MultipartFile> newImages) {
        Product product = productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        validateOwnership(product, requesterId, isAdmin);
        if (product.getStatus() == ProductStatus.EXCHANGED && !isAdmin) {
            throw new BadRequestException("Exchanged products cannot be modified.");
        }
        if (product.getStatus() == ProductStatus.RESERVED && !isAdmin) {
            throw new BadRequestException("Reserved products involved in an agreed exchange cannot be modified.");
        }
        Category category = categoryService.getEntityById(req.getCategoryId());
        Category preferredCategory = req.getPreferredCategoryId() != null
                ? categoryService.getEntityById(req.getPreferredCategoryId())
                : null;

        product.setName(req.getName().trim());
        product.setCategory(category);
        product.setPreferredCategory(preferredCategory);
        product.setDescription(req.getDescription().trim());
        product.setEstimatedValue(req.getEstimatedValue());
        product.setCondition(req.getCondition());
        product.setPreferredExchangeItems(trimToNull(req.getPreferredExchangeItems()));
        product.setLocationName(trimToNull(req.getLocationName()));
        product.setCity(trimToNull(req.getCity()));
        product.setState(trimToNull(req.getState()));
        product.setLatitude(req.getLatitude());
        product.setLongitude(req.getLongitude());

        if (req.getStatus() == ProductStatus.AVAILABLE || req.getStatus() == ProductStatus.INACTIVE) {
            product.setStatus(req.getStatus());
        }

        if (newImages != null && newImages.stream().anyMatch(f -> f != null && !f.isEmpty())) {
            boolean hasPrimary = product.getImages().stream().anyMatch(ProductImage::isPrimaryImage);
            attachImages(product, newImages, !hasPrimary);
        }

        product = productRepository.save(product);
        return dtoMapper.toProductDto(product, null, null);
    }

    @Transactional
    public void deleteProduct(Long productId, Long requesterId, boolean isAdmin) {
        Product product = productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        validateOwnership(product, requesterId, isAdmin);
        if (product.getStatus() == ProductStatus.RESERVED && !isAdmin) {
            throw new BadRequestException("Cannot delete a product that is reserved in an active exchange.");
        }
        if (product.getStatus() == ProductStatus.EXCHANGED && !isAdmin) {
            // Preserve history: mark inactive instead of destroying historical records
            product.setStatus(ProductStatus.INACTIVE);
            productRepository.save(product);
            return;
        }
        try {
            List<String> publicIds = product.getImages().stream()
                    .map(ProductImage::getPublicId)
                    .toList();
            productRepository.delete(product);
            publicIds.forEach(imageStorageService::deleteImage);
        } catch (Exception ex) {
            // If referenced by completed exchange history, soft-deactivate to preserve audit trail
            log.info("Product {} is referenced by exchange history; marking INACTIVE instead.", productId);
            product.setStatus(ProductStatus.INACTIVE);
            productRepository.save(product);
        }
    }

    @Transactional
    public void deleteProductImage(Long productId, Long imageId, Long requesterId, boolean isAdmin) {
        Product product = productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        validateOwnership(product, requesterId, isAdmin);
        ProductImage img = productImageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found."));
        if (!img.getProduct().getId().equals(productId)) {
            throw new BadRequestException("Image does not belong to this product.");
        }
        String publicId = img.getPublicId();
        boolean wasPrimary = img.isPrimaryImage();
        product.getImages().removeIf(i -> i.getId().equals(imageId));
        productImageRepository.delete(img);
        if (wasPrimary && !product.getImages().isEmpty()) {
            product.getImages().get(0).setPrimaryImage(true);
        }
        productRepository.save(product);
        imageStorageService.deleteImage(publicId);
    }

    @Transactional
    public ProductDto getProductDetail(Long productId, Double viewerLat, Double viewerLon, boolean incrementView) {
        Product product = productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        if (incrementView) {
            product.setViewCount((product.getViewCount() == null ? 0L : product.getViewCount()) + 1);
            productRepository.save(product);
        }
        return dtoMapper.toProductDto(product, viewerLat, viewerLon);
    }

    @Transactional(readOnly = true)
    public Product getEntityById(Long productId) {
        return productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getUserProducts(Long ownerId, ProductStatus status) {
        List<Product> list = status == null
                ? productRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId)
                : productRepository.findByOwnerIdAndStatusOrderByCreatedAtDesc(ownerId, status);
        return list.stream().map(p -> dtoMapper.toProductDto(p, null, null)).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getFeaturedProducts(int limit, Double viewerLat, Double viewerLon) {
        List<Product> featured = productRepository.findFeaturedAvailable(PageRequest.of(0, limit));
        if (featured.isEmpty()) {
            featured = productRepository.findRecentAvailable(PageRequest.of(0, limit));
        }
        return featured.stream().map(p -> dtoMapper.toProductDto(p, viewerLat, viewerLon)).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getRecentProducts(int limit, Double viewerLat, Double viewerLon) {
        return productRepository.findRecentAvailable(PageRequest.of(0, limit)).stream()
                .map(p -> dtoMapper.toProductDto(p, viewerLat, viewerLon))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDto> searchProducts(
            String q,
            Long categoryId,
            ProductCondition condition,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String location,
            Double viewerLat,
            Double viewerLon,
            Double maxDistanceKm,
            String sort,
            int page,
            int size,
            Long excludeOwnerId) {

        Sort sortSpec = resolveSort(sort);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(48, Math.max(1, size));

        // If distance filtering is active, fetch a broader slice and filter/paginate accurately by Haversine distance
        if (maxDistanceKm != null && maxDistanceKm > 0 && GeoUtils.isValidCoordinate(viewerLat, viewerLon)) {
            Page<Product> all = productRepository.searchProducts(
                    ProductStatus.AVAILABLE, trimToNull(q), categoryId, condition, minPrice, maxPrice,
                    trimToNull(location), excludeOwnerId, PageRequest.of(0, 500, sortSpec));
            List<ProductDto> filtered = all.getContent().stream()
                    .map(p -> dtoMapper.toProductDto(p, viewerLat, viewerLon))
                    .filter(dto -> dto.getDistanceKm() != null && dto.getDistanceKm() <= maxDistanceKm)
                    .toList();
            if ("distance".equalsIgnoreCase(sort)) {
                filtered = filtered.stream()
                        .sorted(Comparator.comparing(ProductDto::getDistanceKm, Comparator.nullsLast(Comparator.naturalOrder())))
                        .toList();
            }
            int fromIndex = Math.min(safePage * safeSize, filtered.size());
            int toIndex = Math.min(fromIndex + safeSize, filtered.size());
            List<ProductDto> slice = filtered.subList(fromIndex, toIndex);
            int totalPages = (int) Math.ceil((double) filtered.size() / safeSize);
            return PageResponse.<ProductDto>builder()
                    .content(slice)
                    .page(safePage)
                    .size(safeSize)
                    .totalElements(filtered.size())
                    .totalPages(totalPages)
                    .first(safePage == 0)
                    .last(safePage + 1 >= totalPages)
                    .build();
        }

        Page<ProductDto> result = productRepository.searchProducts(
                        ProductStatus.AVAILABLE, trimToNull(q), categoryId, condition, minPrice, maxPrice,
                        trimToNull(location), excludeOwnerId, PageRequest.of(safePage, safeSize, sortSpec))
                .map(p -> dtoMapper.toProductDto(p, viewerLat, viewerLon));
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<ProductDto> findNearbyProducts(double lat, double lon, double radiusKm, Long categoryId, Long excludeOwnerId) {
        double safeRadius = Math.min(500.0, Math.max(0.5, radiusKm));
        double[] box = GeoUtils.boundingBox(lat, lon, safeRadius);
        List<Product> candidates = productRepository.findAvailableInBoundingBox(box[0], box[1], box[2], box[3], categoryId);
        return candidates.stream()
                .filter(p -> excludeOwnerId == null || !p.getOwner().getId().equals(excludeOwnerId))
                .map(p -> dtoMapper.toProductDto(p, lat, lon))
                .filter(dto -> dto.getDistanceKm() != null && dto.getDistanceKm() <= safeRadius)
                .sorted(Comparator.comparing(ProductDto::getDistanceKm))
                .toList();
    }

    private void attachImages(Product product, List<MultipartFile> files, boolean markFirstPrimary) {
        if (files == null || files.isEmpty()) {
            return;
        }
        int existingCount = product.getImages() == null ? 0 : product.getImages().size();
        int maxAllowed = appProperties.getUpload().getMaxImagesPerProduct();
        List<MultipartFile> validFiles = files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();
        if (existingCount + validFiles.size() > maxAllowed) {
            throw new BadRequestException("You can upload at most " + maxAllowed + " images per product.");
        }
        if (product.getImages() == null) {
            product.setImages(new ArrayList<>());
        }
        int order = existingCount;
        for (int i = 0; i < validFiles.size(); i++) {
            ImageStorageService.StoredImage stored = imageStorageService.storeImage(validFiles.get(i), "products");
            ProductImage img = ProductImage.builder()
                    .product(product)
                    .imageUrl(stored.url())
                    .publicId(stored.publicId())
                    .primaryImage(markFirstPrimary && i == 0)
                    .displayOrder(order++)
                    .build();
            product.getImages().add(img);
        }
    }

    private void validateOwnership(Product product, Long requesterId, boolean isAdmin) {
        if (!isAdmin && !product.getOwner().getId().equals(requesterId)) {
            throw new ForbiddenException("You do not have permission to modify this product.");
        }
    }

    private Sort resolveSort(String sort) {
        if (sort == null) return Sort.by(Sort.Direction.DESC, "createdAt");
        return switch (sort.toLowerCase()) {
            case "price_asc", "value_asc" -> Sort.by(Sort.Direction.ASC, "estimatedValue");
            case "price_desc", "value_desc" -> Sort.by(Sort.Direction.DESC, "estimatedValue");
            case "oldest" -> Sort.by(Sort.Direction.ASC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }
}
