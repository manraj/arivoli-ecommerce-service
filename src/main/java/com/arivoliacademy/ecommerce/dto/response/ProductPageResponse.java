package com.arivoliacademy.ecommerce.dto.response;

import java.util.List;

public record ProductPageResponse(
        List<ProductListItemResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
