package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Tenant catalog product (roadmap §4.3). Price and stock are store-level and are not part of the product. */
public record SaveProductRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 200) String slug,
        @Size(max = 120) String brand,
        @Size(max = 500) String shortDescription,
        String description,
        @Size(max = 36) String categoryId,
        /** SUPER_ADMIN without tenant context: required on create unless derived from the category. Ignored on update. */
        @Size(max = 36) String tenantId,
        @Size(max = 500) String primaryImageUrl,
        List<ProductImageRequest> galleryImages,
        Boolean activate
) {
}
