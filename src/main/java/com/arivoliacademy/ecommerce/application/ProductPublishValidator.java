package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.maan.core.exception.BadRequestException;

import java.util.ArrayList;
import java.util.List;

public final class ProductPublishValidator {

    private ProductPublishValidator() {
    }

    public static void validateForActive(ProductEntity product, long activeItemCount) {
        List<String> errors = requiredFieldErrors(product);
        if (product.getCategory() != null && product.getCategory().getStatus() != CategoryStatus.ACTIVE) {
            errors.add("Category must be active.");
        }
        if (activeItemCount == 0) {
            errors.add("Add at least one active item (SKU).");
        }
        throwIfAny(errors);
    }

    /**
     * An ACTIVE product must keep its required fields after the update unless the same request deactivates it.
     * Category status and items are only checked on activation: deactivating a category (BR-8) or an item must not
     * lock editing of products that are already active.
     */
    public static void validateActiveUpdate(ProductEntity product, SaveProductRequest request, CategoryEntity category) {
        if (product.getStatus() != ProductStatus.ACTIVE) {
            return;
        }
        ProductEntity probe = ProductEntity.builder()
                .name(request.name())
                .slug(isBlank(request.slug()) ? SlugUtils.slugify(request.name()) : request.slug())
                .category(category)
                .primaryImageUrl(request.primaryImageUrl())
                .description(request.description())
                .build();
        throwIfAny(requiredFieldErrors(probe));
    }

    private static List<String> requiredFieldErrors(ProductEntity product) {
        List<String> errors = new ArrayList<>();
        if (isBlank(product.getName())) {
            errors.add("Product name is required.");
        }
        if (isBlank(product.getSlug())) {
            errors.add("Slug is required.");
        }
        if (product.getCategory() == null) {
            errors.add("Category is required.");
        }
        if (isBlank(product.getPrimaryImageUrl())) {
            errors.add("Primary image is required.");
        }
        if (isBlank(product.getDescription())) {
            errors.add("Description is required.");
        }
        return errors;
    }

    private static void throwIfAny(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join(" ", errors), "PRODUCT_NOT_PUBLISHABLE");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
