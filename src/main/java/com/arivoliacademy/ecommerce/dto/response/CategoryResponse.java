package com.arivoliacademy.ecommerce.dto.response;

public record CategoryResponse(
        String id,
        String name,
        String slug,
        String parentId
) {
}
