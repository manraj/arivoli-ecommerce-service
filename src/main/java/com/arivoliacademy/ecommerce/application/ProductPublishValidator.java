package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.maan.core.exception.BadRequestException;

import java.util.ArrayList;
import java.util.List;

public final class ProductPublishValidator {

    private ProductPublishValidator() {
    }

    public static void validateForActive(ProductEntity product) {
        List<String> errors = new ArrayList<>();

        if (isBlank(product.getName())) {
            errors.add("Product name is required.");
        }
        if (isBlank(product.getSlug())) {
            errors.add("Slug is required.");
        }
        if (isBlank(product.getSku())) {
            errors.add("SKU is required.");
        }
        if (product.getCategory() == null) {
            errors.add("Category is required.");
        }
        if (product.getRegularPrice() == null) {
            errors.add("Regular price is required.");
        } else if (product.getRegularPrice().signum() < 0) {
            errors.add("Regular price cannot be negative.");
        }
        if (product.getSalePrice() != null
                && product.getRegularPrice() != null
                && product.getSalePrice().compareTo(product.getRegularPrice()) >= 0) {
            errors.add("Sale price must be less than regular price.");
        }
        if (isBlank(product.getPrimaryImageUrl())) {
            errors.add("Primary image is required.");
        }
        if (isBlank(product.getDescription())) {
            errors.add("Description is required.");
        }
        if (product.isTrackInventory() && product.getStockQuantity() < 0) {
            errors.add("Stock quantity cannot be negative.");
        }

        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join(" ", errors));
        }
    }

    public static void validateActiveUpdate(ProductEntity product, SaveProductRequest request) {
        if (product.getStatus() != ProductStatus.ACTIVE) {
            return;
        }
        ProductEntity probe = ProductEntity.builder()
                .name(request.name())
                .slug(request.slug())
                .sku(request.sku())
                .category(product.getCategory())
                .regularPrice(request.regularPrice())
                .salePrice(request.salePrice())
                .primaryImageUrl(request.primaryImageUrl())
                .description(request.description())
                .trackInventory(Boolean.TRUE.equals(request.trackInventory()))
                .stockQuantity(request.stockQuantity() != null ? request.stockQuantity() : product.getStockQuantity())
                .build();
        validateForActive(probe);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
