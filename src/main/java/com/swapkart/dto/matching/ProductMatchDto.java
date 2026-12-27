package com.swapkart.dto.matching;

import com.swapkart.dto.product.ProductDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductMatchDto {
    private ProductDto product;
    private Long matchedWithMyProductId;
    private String matchedWithMyProductName;
    private int matchScore;
    private List<String> reasons;
}
