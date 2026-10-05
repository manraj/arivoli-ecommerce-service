package com.arivoliacademy.ecommerce.dto.request;

import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Create and update payload. {@code tenantId} is honoured for SUPER_ADMIN on create only;
 * {@code version} is required on update and ignored on create.
 */
public record SaveCategoryRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 120) String slug,
        @Size(max = 36) String parentId,
        @Size(max = 500) String description,
        @Size(max = 500) String imageUrl,
        @Min(0) @Max(100000) Integer sortOrder,
        CategoryStatus status,
        @Size(max = 36) String tenantId,
        Long version
) {
}
