package com.swapkart.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

public class ReviewDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewDto {
        private Long id;
        private Long exchangeId;
        private String exchangeReferenceCode;
        private Long reviewerId;
        private String reviewerName;
        private String reviewerImageUrl;
        private Long revieweeId;
        private String revieweeName;
        private Integer rating;
        private String comment;
        private Instant createdAt;
    }

    @Data
    public static class CreateReviewRequest {
        @NotNull(message = "Exchange ID is required")
        private Long exchangeId;

        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        private Integer rating;

        @Size(max = 2000, message = "Review comment is too long")
        private String comment;
    }
}
