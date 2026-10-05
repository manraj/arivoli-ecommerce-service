package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.StoreStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record StoreResponse(
        String storeId,
        String tenantId,
        String organizationId,
        String slug,
        String displayName,
        String phone,
        String email,
        StoreStatus status,
        BigDecimal minOrderAmount,
        BigDecimal deliveryFee,
        boolean codEnabled,
        String createdBy,
        Instant createdDate,
        String updatedBy,
        Instant updatedDate,
        Long version
) {
}
