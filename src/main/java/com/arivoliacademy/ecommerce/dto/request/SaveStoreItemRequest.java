package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Listing and price of one item in one store (roadmap §4.5, D-7). {@code version} is null when the store has never
 * priced the item.
 */
public record SaveStoreItemRequest(
        @NotNull Boolean listed,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2) BigDecimal mrp,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2) BigDecimal sellingPrice,
        Long version
) {
}
