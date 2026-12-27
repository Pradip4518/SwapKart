package com.swapkart.dto.product;

import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductSaveRequest {

    @NotBlank(message = "Product name is required")
    @Size(min = 3, max = 160, message = "Product name must be between 3 and 160 characters")
    private String name;

    @NotNull(message = "Category is required")
    private Long categoryId;

    @NotBlank(message = "Description is required")
    @Size(min = 10, max = 5000, message = "Description must be between 10 and 5000 characters")
    private String description;

    @NotNull(message = "Estimated value is required")
    @DecimalMin(value = "0.01", message = "Estimated value must be greater than zero")
    @DecimalMax(value = "99999999.99", message = "Estimated value is too large")
    private BigDecimal estimatedValue;

    @NotNull(message = "Product condition is required")
    private ProductCondition condition;

    @Size(max = 500, message = "Preferred exchange items must be at most 500 characters")
    private String preferredExchangeItems;

    private Long preferredCategoryId;

    @Size(max = 180)
    private String locationName;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String state;

    private Double latitude;
    private Double longitude;

    private ProductStatus status = ProductStatus.AVAILABLE;
}
