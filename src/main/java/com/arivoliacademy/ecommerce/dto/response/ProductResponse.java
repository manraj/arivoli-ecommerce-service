package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.StockStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductResponse(
        String id,
        String name,
        String slug,
        String sku,
        String shortDescription,
        String description,
        CategorySummaryResponse category,
        BigDecimal regularPrice,
        BigDecimal salePrice,
        ProductStatus status,
        boolean trackInventory,
        int stockQuantity,
        StockStatus stockStatus,
        String primaryImageUrl,
        List<ProductImageResponse> galleryImages,
        String createdBy,
        Instant createdDate,
        String updatedBy,
        Instant updatedDate
) {
}
