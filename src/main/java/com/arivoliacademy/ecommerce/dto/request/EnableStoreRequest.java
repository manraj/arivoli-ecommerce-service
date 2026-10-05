package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Orchestration resolves {@code tenantId} / {@code organizationId} from organization-service for the unit.
 */
public record EnableStoreRequest(
        @NotBlank @Size(max = 36) String storeId,
        @NotBlank @Size(max = 36) String tenantId,
        @NotBlank @Size(max = 36) String organizationId,
        @Size(max = 80) String slug,
        @NotBlank @Size(min = 2, max = 150) String displayName,
        @Size(max = 20) String phone,
        @Email @Size(max = 150) String email,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minOrderAmount,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal deliveryFee,
        Boolean codEnabled
) {
}
