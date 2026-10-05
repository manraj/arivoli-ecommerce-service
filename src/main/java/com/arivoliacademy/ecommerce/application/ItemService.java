package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.SaveItemRequest;
import com.arivoliacademy.ecommerce.dto.response.ItemResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Items (SKUs) of tenant products, roadmap §4.4. Items follow governance D-4 on their own origin; adding an item
 * changes the product, so it requires edit rights on the product.
 */
@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final AccessGuard accessGuard;
    private final CatalogEditPolicy editPolicy;

    @Transactional(readOnly = true)
    public List<ItemResponse> listProductItems(String productId) {
        ProductEntity product = requireProduct(productId);
        return itemRepository.findByProductIdOrderByCreatedDateAsc(product.getId()).stream()
                .map(item -> toResponse(item, canEdit(item)))
                .toList();
    }

    @Transactional
    public ItemResponse createItem(String productId, SaveItemRequest request) {
        ProductEntity product = requireProduct(productId);
        if (!canEditProduct(product)) {
            throw new ForbiddenException(
                    "This product was created by another store or organization; you cannot add items to it.",
                    "PRODUCT_EDIT_NOT_ALLOWED");
        }
        accessGuard.requireActiveOrganizationUnitId();

        ItemEntity item = new ItemEntity();
        item.setTenantId(product.getTenantId());
        item.setProductId(product.getId());
        item.setOriginOrganizationId(editPolicy.originOrganizationIdForCreate());
        item.setOriginStoreId(editPolicy.originStoreIdForCreate());
        item.setStatus(ItemStatus.ACTIVE);
        applyRequest(item, request);
        requireVariantLabelsForNewItem(item);
        requireUniqueCodes(item);
        return toResponse(itemRepository.save(item), true);
    }

    @Transactional
    public ItemResponse updateItem(String itemId, SaveItemRequest request) {
        ItemEntity item = requireEditableItem(itemId);
        applyRequest(item, request);
        if (item.getVariantLabel() == null && itemRepository.countByProductId(item.getProductId()) > 1) {
            throw variantLabelRequired("Variant label is required when the product has more than one item.");
        }
        requireUniqueCodes(item);
        return toResponse(itemRepository.save(item), true);
    }

    @Transactional
    public ItemResponse activateItem(String itemId) {
        return changeStatus(itemId, ItemStatus.ACTIVE);
    }

    @Transactional
    public ItemResponse deactivateItem(String itemId) {
        return changeStatus(itemId, ItemStatus.INACTIVE);
    }

    private ItemResponse changeStatus(String itemId, ItemStatus status) {
        ItemEntity item = requireEditableItem(itemId);
        item.setStatus(status);
        return toResponse(itemRepository.save(item), true);
    }

    private static void applyRequest(ItemEntity item, SaveItemRequest request) {
        item.setSku(request.sku().trim());
        item.setBarcode(blankToNull(request.barcode()));
        item.setVariantLabel(blankToNull(request.variantLabel()));
        item.setUnitOfMeasure(request.unitOfMeasure());
        item.setNetQuantity(request.netQuantity());
        item.setImageUrl(blankToNull(request.imageUrl()));
        item.setHsnCode(blankToNull(request.hsnCode()));
    }

    /** A second item turns the product into a variant product, so every item then needs a label. */
    private void requireVariantLabelsForNewItem(ItemEntity item) {
        if (itemRepository.countByProductId(item.getProductId()) == 0) {
            return;
        }
        if (item.getVariantLabel() == null) {
            throw variantLabelRequired("Variant label is required when the product has more than one item.");
        }
        if (itemRepository.existsByProductIdAndVariantLabelIsNull(item.getProductId())) {
            throw variantLabelRequired("Give the existing item a variant label before adding another item.");
        }
    }

    private void requireUniqueCodes(ItemEntity item) {
        String tenantId = item.getTenantId();
        boolean skuTaken = item.getId() == null
                ? itemRepository.existsByTenantIdAndSkuIgnoreCase(tenantId, item.getSku())
                : itemRepository.existsByTenantIdAndSkuIgnoreCaseAndIdNot(tenantId, item.getSku(), item.getId());
        if (skuTaken) {
            throw new ConflictException("SKU is already in use: " + item.getSku(), "SKU_EXISTS");
        }
        if (item.getBarcode() == null) {
            return;
        }
        boolean barcodeTaken = item.getId() == null
                ? itemRepository.existsByTenantIdAndBarcode(tenantId, item.getBarcode())
                : itemRepository.existsByTenantIdAndBarcodeAndIdNot(tenantId, item.getBarcode(), item.getId());
        if (barcodeTaken) {
            throw new ConflictException("Barcode is already in use: " + item.getBarcode(), "BARCODE_EXISTS");
        }
    }

    private ItemEntity requireEditableItem(String itemId) {
        ItemEntity item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found: " + itemId));
        accessGuard.requireTenant(item.getTenantId());
        if (!canEdit(item)) {
            throw new ForbiddenException(
                    "This item was created by another store or organization and cannot be changed here.",
                    "ITEM_EDIT_NOT_ALLOWED");
        }
        return item;
    }

    private ProductEntity requireProduct(String productId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        accessGuard.requireTenant(product.getTenantId());
        return product;
    }

    private boolean canEditProduct(ProductEntity product) {
        return editPolicy.canEdit(
                product.getTenantId(),
                product.getOriginOrganizationId(),
                product.getOriginStoreId(),
                EcommercePermissions.PRODUCT_ADMIN_UPDATE);
    }

    private boolean canEdit(ItemEntity item) {
        return editPolicy.canEdit(
                item.getTenantId(),
                item.getOriginOrganizationId(),
                item.getOriginStoreId(),
                EcommercePermissions.PRODUCT_ADMIN_UPDATE);
    }

    private static BadRequestException variantLabelRequired(String message) {
        return new BadRequestException(message, "ITEM_VARIANT_LABEL_REQUIRED");
    }

    private static ItemResponse toResponse(ItemEntity item, boolean canEdit) {
        return new ItemResponse(
                item.getId(),
                item.getTenantId(),
                item.getProductId(),
                item.getSku(),
                item.getBarcode(),
                item.getVariantLabel(),
                item.getUnitOfMeasure(),
                item.getNetQuantity(),
                item.getImageUrl(),
                item.getHsnCode(),
                item.getStatus(),
                item.getOriginOrganizationId(),
                item.getOriginStoreId(),
                canEdit,
                item.getCreatedBy(),
                item.getCreatedDate(),
                item.getUpdatedBy(),
                item.getUpdatedDate(),
                item.getVersion()
        );
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
