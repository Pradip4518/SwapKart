package com.swapkart.service;

import com.swapkart.dto.review.ReviewDtos;
import com.swapkart.entity.ExchangeRequest;
import com.swapkart.entity.Review;
import com.swapkart.entity.User;
import com.swapkart.enums.ExchangeStatus;
import com.swapkart.enums.NotificationType;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ConflictException;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.ExchangeRequestRepository;
import com.swapkart.repository.ReviewRepository;
import com.swapkart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ExchangeRequestRepository exchangeRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final DtoMapper dtoMapper;

    @Transactional
    public ReviewDtos.ReviewDto createReview(Long reviewerId, ReviewDtos.CreateReviewRequest req) {
        ExchangeRequest exchange = exchangeRepository.findById(req.getExchangeId())
                .orElseThrow(() -> new ResourceNotFoundException("Exchange not found."));

        if (!exchange.isParticipant(reviewerId)) {
            throw new ForbiddenException("Only participants of this exchange can submit a review.");
        }
        if (exchange.getStatus() != ExchangeStatus.COMPLETED) {
            throw new BadRequestException("Reviews can only be submitted after the exchange is COMPLETED.");
        }
        if (reviewRepository.existsByExchangeRequestIdAndReviewerId(exchange.getId(), reviewerId)) {
            throw new ConflictException("You have already reviewed this exchange.");
        }

        User reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer not found."));
        User reviewee = reviewerId.equals(exchange.getRequester().getId())
                ? exchange.getReceiver()
                : exchange.getRequester();

        Review review = Review.builder()
                .exchangeRequest(exchange)
                .reviewer(reviewer)
                .reviewee(reviewee)
                .rating(req.getRating())
                .comment(req.getComment() != null ? req.getComment().trim() : null)
                .build();
        review = reviewRepository.save(review);

        recalculateUserRating(reviewee);

        notificationService.create(
                reviewee,
                NotificationType.NEW_REVIEW,
                "New " + req.getRating() + "-star review received",
                reviewer.getFullName() + " left you a review for exchange " + exchange.getReferenceCode() + ".",
                "/reviews"
        );

        return dtoMapper.toReviewDto(review);
    }

    @Transactional(readOnly = true)
    public List<ReviewDtos.ReviewDto> getReviewsForUser(Long userId) {
        return reviewRepository.findByRevieweeIdOrderByCreatedAtDesc(userId).stream()
                .map(dtoMapper::toReviewDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewDtos.ReviewDto> getReviewsByUser(Long userId) {
        return reviewRepository.findByReviewerIdOrderByCreatedAtDesc(userId).stream()
                .map(dtoMapper::toReviewDto)
                .toList();
    }

    private void recalculateUserRating(User user) {
        List<Object[]> stats = reviewRepository.getRatingStatsForUser(user.getId());
        if (!stats.isEmpty() && stats.get(0)[0] != null) {
            double avg = ((Number) stats.get(0)[0]).doubleValue();
            int count = ((Number) stats.get(0)[1]).intValue();
            user.setAverageRating(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
            user.setReviewCount(count);
        } else {
            user.setAverageRating(BigDecimal.ZERO);
            user.setReviewCount(0);
        }
        userRepository.save(user);
    }
}
