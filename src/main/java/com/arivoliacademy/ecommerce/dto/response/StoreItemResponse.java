package com.arivoliacademy.ecommerce.dto.response;

import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A tenant item as seen by one store. Store fields ({@code storeItemId}, prices, audit, {@code version}) are null
 * until the store prices the item; {@code listed} is then false.
 */
public record StoreItemResponse(
        String storeId,
        String itemId,
        String productId,
        String productName,
        String brand,
        String categoryId,
        String categoryName,
        String sku,
        String barcode,
        String variantLabel,
        UnitOfMeasure unitOfMeasure,
        BigDecimal netQuantity,
        String imageUrl,
        ItemStatus itemStatus,
        ProductStatus productStatus,
        String storeItemId,
        boolean listed,
        BigDecimal mrp,
        BigDecimal sellingPrice,
        String updatedBy,
        Instant updatedDate,
        Long version
) {
}
