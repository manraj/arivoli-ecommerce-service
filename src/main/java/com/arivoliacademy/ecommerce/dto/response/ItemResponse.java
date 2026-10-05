package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;

public record ItemResponse(
        String id,
        String tenantId,
        String productId,
        String sku,
        String barcode,
        String variantLabel,
        UnitOfMeasure unitOfMeasure,
        BigDecimal netQuantity,
        String imageUrl,
        String hsnCode,
        ItemStatus status,
        String originOrganizationId,
        String originStoreId,
        boolean canEdit,
        String createdBy,
        Instant createdDate,
        String updatedBy,
        Instant updatedDate,
        Long version
) {
}
