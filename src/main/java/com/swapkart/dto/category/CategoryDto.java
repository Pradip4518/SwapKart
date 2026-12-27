package com.swapkart.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDto {
    private Long id;
    private String name;
    private String slug;
    private String description;
    private String iconClass;
    private boolean active;
    private Integer displayOrder;
    private long productCount;

    @Data
    public static class SaveRequest {
        @NotBlank(message = "Category name is required")
        @Size(min = 2, max = 100)
        private String name;

        @Size(max = 300)
        private String description;

        @Size(max = 80)
        private String iconClass;

        private boolean active = true;
        private Integer displayOrder = 0;
    }
}
