package com.swapkart.dto.user;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPublicDto {
    private Long id;
    private String fullName;
    private String profileImageUrl;
    private String bio;
    private String city;
    private String state;
    private BigDecimal averageRating;
    private Integer reviewCount;
    private Integer completedExchangesCount;
    private Instant memberSince;
}
