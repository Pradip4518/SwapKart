package com.swapkart.service;

import com.swapkart.dto.PageResponse;
import com.swapkart.dto.admin.AdminDtos;
import com.swapkart.dto.exchange.ExchangeDto;
import com.swapkart.dto.product.ProductDto;
import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.dto.user.UserProfileDto;
import com.swapkart.entity.Product;
import com.swapkart.entity.User;
import com.swapkart.enums.*;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ExchangeRequestRepository exchangeRepository;
    private final ReportRepository reportRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationService notificationService;
    private final MessageService messageService;
    private final DtoMapper dtoMapper;

    @Transactional(readOnly = true)
    public AdminDtos.AdminDashboardDto getAdminDashboard() {
        Map<String, Long> productsByCat = new LinkedHashMap<>();
        for (Object[] row : productRepository.countProductsByCategory()) {
            productsByCat.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        Map<String, Long> exchangesByStatus = new LinkedHashMap<>();
        for (Object[] row : exchangeRepository.countExchangesByStatus()) {
            exchangesByStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }

        return AdminDtos.AdminDashboardDto.builder()
                .totalUsers(userRepository.count())
                .activeUsers(userRepository.countByAccountStatus(AccountStatus.ACTIVE))
                .suspendedUsers(userRepository.countByAccountStatus(AccountStatus.SUSPENDED))
                .totalProducts(productRepository.count())
                .availableProducts(productRepository.countByStatus(ProductStatus.AVAILABLE))
                .reservedProducts(productRepository.countByStatus(ProductStatus.RESERVED))
                .exchangedProducts(productRepository.countByStatus(ProductStatus.EXCHANGED))
                .totalExchanges(exchangeRepository.count())
                .pendingExchanges(exchangeRepository.countByStatusIn(EnumSet.of(ExchangeStatus.REQUESTED, ExchangeStatus.NEGOTIATING)))
                .completedExchanges(exchangeRepository.countByStatus(ExchangeStatus.COMPLETED))
                .disputedExchanges(exchangeRepository.countByStatus(ExchangeStatus.DISPUTED))
                .openReports(reportRepository.countByStatus(ReportStatus.OPEN))
                .totalReviews(reviewRepository.count())
                .totalCategories(categoryRepository.count())
                .productsByCategory(productsByCat)
                .exchangesByStatus(exchangesByStatus)
                .build();
    }

    @Transactional(readOnly = true)
    public AdminDtos.UserDashboardDto getUserDashboard(Long userId) {
        return AdminDtos.UserDashboardDto.builder()
                .totalProducts(productRepository.countByOwnerId(userId))
                .availableProducts(productRepository.countByOwnerIdAndStatus(userId, ProductStatus.AVAILABLE))
                .reservedProducts(productRepository.countByOwnerIdAndStatus(userId, ProductStatus.RESERVED))
                .exchangedProducts(productRepository.countByOwnerIdAndStatus(userId, ProductStatus.EXCHANGED))
                .activeExchanges(exchangeRepository.countByParticipantAndStatusIn(userId,
                        EnumSet.of(ExchangeStatus.REQUESTED, ExchangeStatus.NEGOTIATING, ExchangeStatus.AGREED, ExchangeStatus.MEETING_ARRANGED)))
                .pendingRequests(exchangeRepository.countByParticipantAndStatusIn(userId,
                        EnumSet.of(ExchangeStatus.REQUESTED, ExchangeStatus.NEGOTIATING)))
                .completedExchanges(exchangeRepository.countByParticipantAndStatusIn(userId,
                        EnumSet.of(ExchangeStatus.COMPLETED)))
                .rejectedRequests(exchangeRepository.countByParticipantAndStatusIn(userId,
                        EnumSet.of(ExchangeStatus.REJECTED)))
                .unreadNotifications(notificationService.getUnreadCount(userId))
                .unreadMessages(messageService.getUnreadCount(userId))
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserProfileDto> listUsers(String q, AccountStatus status, int page, int size) {
        Page<UserProfileDto> result = userRepository
                .searchUsers(q, status, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(dtoMapper::toUserProfile);
        return PageResponse.from(result);
    }

    @Transactional
    public UserProfileDto updateUserStatus(Long targetUserId, Long adminId, AccountStatus newStatus) {
        if (targetUserId.equals(adminId)) {
            throw new BadRequestException("You cannot suspend your own administrator account.");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        user.setAccountStatus(newStatus);
        user = userRepository.save(user);
        return dtoMapper.toUserProfile(user);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDto> listProducts(String q, ProductStatus status, Long categoryId, int page, int size) {
        Page<ProductDto> result = productRepository
                .adminSearchProducts(q, status, categoryId, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(p -> dtoMapper.toProductDto(p, null, null));
        return PageResponse.from(result);
    }

    @Transactional
    public ProductDto toggleProductFeatured(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        product.setFeatured(!product.isFeatured());
        return dtoMapper.toProductDto(productRepository.save(product), null, null);
    }

    @Transactional
    public ProductDto updateProductStatus(Long productId, ProductStatus status) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        product.setStatus(status);
        return dtoMapper.toProductDto(productRepository.save(product), null, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExchangeDto> listExchanges(String q, ExchangeStatus status, int page, int size) {
        Page<ExchangeDto> result = exchangeRepository
                .adminSearch(q, status, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(e -> dtoMapper.toExchangeDto(e, null, false));
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewDtos.ReviewDto> listReviews(int page, int size) {
        Page<ReviewDtos.ReviewDto> result = reviewRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(dtoMapper::toReviewDto);
        return PageResponse.from(result);
    }

    @Transactional
    public void deleteReview(Long reviewId) {
        if (!reviewRepository.existsById(reviewId)) {
            throw new ResourceNotFoundException("Review not found.");
        }
        reviewRepository.deleteById(reviewId);
    }
}
