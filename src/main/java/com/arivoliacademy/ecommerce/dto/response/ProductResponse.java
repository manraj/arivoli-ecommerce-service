package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;

import java.time.Instant;
import java.util.List;

public record ProductResponse(
        String id,
        String tenantId,
        String name,
        String slug,
        String brand,
        String shortDescription,
        String description,
        CategorySummaryResponse category,
        ProductStatus status,
        String primaryImageUrl,
        List<ProductImageResponse> galleryImages,
        String originOrganizationId,
        String originStoreId,
        /** Edit governance (D-4) for the current user. */
        boolean canEdit,
        String createdBy,
        Instant createdDate,
        String updatedBy,
        Instant updatedDate,
        Long version
) {
}
