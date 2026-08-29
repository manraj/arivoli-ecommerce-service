package com.arivoliacademy.ecommerce.dto.response;

public record ProductImageResponse(
        String id,
        String url,
        int sortOrder,
        boolean primary
) {
}
