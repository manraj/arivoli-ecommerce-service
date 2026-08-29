package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SaveProductRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 200) String slug,
        @Size(max = 80) String sku,
        @Size(max = 500) String shortDescription,
        String description,
        String categoryId,
        @DecimalMin(value = "0.0", inclusive = true) BigDecimal regularPrice,
        @DecimalMin(value = "0.0", inclusive = true) BigDecimal salePrice,
        Boolean trackInventory,
        Integer stockQuantity,
        @Size(max = 500) String primaryImageUrl,
        List<ProductImageRequest> galleryImages,
        Boolean activate
) {
}
