package com.arivoliacademy.ecommerce.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReorderCategoryItem(
        @NotBlank @Size(max = 36) String id,
        @NotNull @Min(0) @Max(100000) Integer sortOrder
) {
}
