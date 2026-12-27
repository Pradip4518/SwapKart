package com.swapkart.dto.user;

import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.Role;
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
public class UserProfileDto {
    private Long id;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String profileImageUrl;
    private String bio;
    private String locationName;
    private String city;
    private String state;
    private Double latitude;
    private Double longitude;
    private Role role;
    private AccountStatus accountStatus;
    private BigDecimal averageRating;
    private Integer reviewCount;
    private Integer completedExchangesCount;
    private Instant createdAt;
}
