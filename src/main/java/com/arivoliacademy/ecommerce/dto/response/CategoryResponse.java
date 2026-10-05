package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * {@code children} is only populated by the tree endpoint; flat list and details omit it.
 * {@code canEdit} applies the catalog edit governance for the current user.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CategoryResponse(
        String id,
        String tenantId,
        String parentId,
        String parentName,
        String name,
        String slug,
        String path,
        int depth,
        String description,
        String imageUrl,
        int sortOrder,
        CategoryStatus status,
        int childCount,
        long productCount,
        String originOrganizationId,
        String originStoreId,
        boolean canEdit,
        String createdBy,
        Instant createdDate,
        String updatedBy,
        Instant updatedDate,
        Long version,
        List<CategoryResponse> children
) {
}
