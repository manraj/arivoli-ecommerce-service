package com.arivoliacademy.ecommerce.dto.request;

import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Item (SKU) of a tenant product, roadmap §4.4. */
public record SaveItemRequest(
        @NotBlank @Size(max = 80)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "may contain only letters, digits, '.', '_' and '-'")
        String sku,
        @Pattern(regexp = "^(\\d{8,14})?$", message = "must be an 8–14 digit EAN/UPC barcode")
        String barcode,
        @Size(max = 80) String variantLabel,
        @NotNull UnitOfMeasure unitOfMeasure,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
        BigDecimal netQuantity,
        @Size(max = 500) String imageUrl,
        @Pattern(regexp = "^(\\d{4,8})?$", message = "must be a 4–8 digit HSN code")
        String hsnCode
) {
}
