package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductImageRequest(
        @NotBlank @Size(max = 500) String url,
        Integer sortOrder,
        Boolean primary
) {
}
