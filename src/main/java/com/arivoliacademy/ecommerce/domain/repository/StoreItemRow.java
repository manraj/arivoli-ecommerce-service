package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.entity.StoreItemEntity;

/** A tenant item with its product, category and (possibly missing) price row for one store. */
public record StoreItemRow(
        ItemEntity item,
        ProductEntity product,
        CategoryEntity category,
        StoreItemEntity storeItem
) {
}
