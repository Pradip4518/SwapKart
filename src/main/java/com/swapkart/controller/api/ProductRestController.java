package com.swapkart.controller.api;

import com.swapkart.dto.ApiResponse;
import com.swapkart.dto.PageResponse;
import com.swapkart.dto.matching.ProductMatchDto;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.dto.product.ProductSaveRequest;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import com.swapkart.security.SecurityUtils;
import com.swapkart.service.MatchingService;
import com.swapkart.service.ProductService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Products")
public class ProductRestController {

    private final ProductService productService;
    private final MatchingService matchingService;

    @GetMapping({"", "/search"})
    public ResponseEntity<ApiResponse<PageResponse<ProductDto>>> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) ProductCondition condition,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(required = false) Double maxDistanceKm,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        PageResponse<ProductDto> results = productService.searchProducts(
                q, categoryId, condition, minPrice, maxPrice, location,
                lat, lon, maxDistanceKm, sort, page, size, null);
        return ResponseEntity.ok(ApiResponse.ok(results));
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<List<ProductDto>>> nearbyProducts(
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(defaultValue = "25") double radiusKm,
            @RequestParam(required = false) Long categoryId) {
        Long currentUserId = SecurityUtils.getCurrentUserIdOrNull();
        return ResponseEntity.ok(ApiResponse.ok(productService.findNearbyProducts(lat, lon, radiusKm, categoryId, currentUserId)));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<ProductDto>>> myProducts(@RequestParam(required = false) ProductStatus status) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(productService.getUserProducts(userId, status)));
    }

    @GetMapping("/matches")
    public ResponseEntity<ApiResponse<List<ProductMatchDto>>> getMatches(@RequestParam(defaultValue = "8") int limit) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok(matchingService.findMatchesForUser(userId, limit)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductDto>> getProduct(
            @PathVariable Long id,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon) {
        return ResponseEntity.ok(ApiResponse.ok(productService.getProductDetail(id, lat, lon, false)));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ProductDto>> createProductJson(@Valid @RequestBody ProductSaveRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ProductDto created = productService.createProduct(userId, request, List.of());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product listed successfully.", created));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProductDto>> createProductMultipart(
            @Valid @RequestPart("product") ProductSaveRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ProductDto created = productService.createProduct(userId, request, images);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product listed successfully.", created));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ProductDto>> updateProductJson(
            @PathVariable Long id,
            @Valid @RequestBody ProductSaveRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ProductDto updated = productService.updateProduct(id, userId, SecurityUtils.isAdmin(), request, List.of());
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully.", updated));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProductDto>> updateProductMultipart(
            @PathVariable Long id,
            @Valid @RequestPart("product") ProductSaveRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        Long userId = SecurityUtils.requireCurrentUserId();
        ProductDto updated = productService.updateProduct(id, userId, SecurityUtils.isAdmin(), request, images);
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully.", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        productService.deleteProduct(id, userId, SecurityUtils.isAdmin());
        return ResponseEntity.ok(ApiResponse.okMessage("Product removed successfully."));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ResponseEntity<ApiResponse<Void>> deleteProductImage(@PathVariable Long id, @PathVariable Long imageId) {
        Long userId = SecurityUtils.requireCurrentUserId();
        productService.deleteProductImage(id, imageId, userId, SecurityUtils.isAdmin());
        return ResponseEntity.ok(ApiResponse.okMessage("Image deleted."));
    }
}
