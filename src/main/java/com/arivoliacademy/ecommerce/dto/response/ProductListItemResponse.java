package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.StockStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductListItemResponse(
        String id,
        String name,
        String slug,
        String sku,
        String categoryName,
        BigDecimal regularPrice,
        BigDecimal salePrice,
        ProductStatus status,
        StockStatus stockStatus,
        Integer stockQuantity,
        boolean trackInventory,
        String primaryImageUrl,
        Instant updatedDate
) {
}
