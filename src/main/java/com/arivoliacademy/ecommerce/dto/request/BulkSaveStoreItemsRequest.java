package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Bulk price update for one store; applied in a single transaction (all rows or none). */
public record BulkSaveStoreItemsRequest(
        @NotEmpty @Size(max = 200) List<@Valid @NotNull Row> items
) {

    public record Row(
            @NotBlank String itemId,
            @NotNull Boolean listed,
            @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2) BigDecimal mrp,
            @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2) BigDecimal sellingPrice,
            Long version
    ) {

        public SaveStoreItemRequest toSaveRequest() {
            return new SaveStoreItemRequest(listed, mrp, sellingPrice, version);
        }
    }
}
