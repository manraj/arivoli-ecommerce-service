package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;

import java.time.Instant;

public record ProductListItemResponse(
        String id,
        String tenantId,
        String name,
        String slug,
        String brand,
        String categoryId,
        String categoryName,
        ProductStatus status,
        String primaryImageUrl,
        long itemCount,
        String originStoreId,
        boolean canEdit,
        Instant updatedDate
) {
}
