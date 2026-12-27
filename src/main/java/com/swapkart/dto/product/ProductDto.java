package com.swapkart.dto.product;

import com.swapkart.dto.user.UserPublicDto;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDto {
    private Long id;
    private String name;
    private String description;
    private BigDecimal estimatedValue;
    private ProductCondition condition;
    private String conditionDisplay;
    private ProductStatus status;
    private String statusDisplay;
    private Long categoryId;
    private String categoryName;
    private String categorySlug;
    private Long preferredCategoryId;
    private String preferredCategoryName;
    private String preferredExchangeItems;
    private String locationName;
    private String city;
    private String state;
    private Double approximateLatitude;
    private Double approximateLongitude;
    private Double distanceKm;
    private boolean featured;
    private Long viewCount;
    private String primaryImageUrl;
    private List<ProductImageDto> images;
    private UserPublicDto owner;
    private Instant createdAt;
    private Instant updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductImageDto {
        private Long id;
        private String imageUrl;
        private boolean primaryImage;
        private Integer displayOrder;
    }
}
