package com.swapkart.repository;

import com.swapkart.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByExchangeRequestIdAndReviewerId(Long exchangeRequestId, Long reviewerId);

    List<Review> findByRevieweeIdOrderByCreatedAtDesc(Long revieweeId);

    List<Review> findByReviewerIdOrderByCreatedAtDesc(Long reviewerId);

    List<Review> findByExchangeRequestId(Long exchangeRequestId);

    Page<Review> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT AVG(r.rating), COUNT(r) FROM Review r WHERE r.reviewee.id = :userId")
    List<Object[]> getRatingStatsForUser(@Param("userId") Long userId);
}
