package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateStoreRequest(
        @NotBlank @Size(max = 80) String slug,
        @NotBlank @Size(min = 2, max = 150) String displayName,
        @Size(max = 20) String phone,
        @Email @Size(max = 150) String email,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minOrderAmount,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal deliveryFee,
        @NotNull Boolean codEnabled,
        @NotNull Long version
) {
}
