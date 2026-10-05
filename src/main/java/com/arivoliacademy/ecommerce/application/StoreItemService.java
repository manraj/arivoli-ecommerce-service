package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.EcommerceStoreEntity;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.entity.StoreItemEntity;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.StoreItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.StoreItemRow;
import com.arivoliacademy.ecommerce.dto.request.BulkSaveStoreItemsRequest;
import com.arivoliacademy.ecommerce.dto.request.SaveStoreItemRequest;
import com.arivoliacademy.ecommerce.dto.response.StoreItemResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Store assortment and pricing, roadmap §4.5 and D-7: every tenant item can be priced and listed per store. Store
 * scope follows §5.3 through {@link StoreService#requireStore(String)}.
 */
@Service
@RequiredArgsConstructor
public class StoreItemService {

    private static final int MAX_PAGE_SIZE = 200;

    private final StoreService storeService;
    private final StoreItemRepository storeItemRepository;
    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public PageResponse<StoreItemResponse> listStoreItems(
            String storeId, String search, String categoryId, Boolean listed, int page, int size) {
        EcommerceStoreEntity store = storeService.requireStore(storeId);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        Page<StoreItemRow> result = storeItemRepository.findStoreItemRows(
                store.getStoreId(),
                store.getTenantId(),
                StringUtils.hasText(categoryId) ? categoryId.trim() : "",
                searchPattern(search),
                listedFilter(listed),
                pageable);
        List<StoreItemResponse> content = result.getContent().stream()
                .map(row -> toResponse(store.getStoreId(), row))
                .toList();
        return PageResponse.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional
    public StoreItemResponse saveStoreItem(String storeId, String itemId, SaveStoreItemRequest request) {
        EcommerceStoreEntity store = storeService.requireStore(storeId);
        write(store, prepare(store, itemId, request));
        return rowsFor(store, List.of(itemId)).getFirst();
    }

    /** Validates every row before writing any, so a rejected batch leaves the store's prices untouched. */
    @Transactional
    public List<StoreItemResponse> saveStoreItems(String storeId, BulkSaveStoreItemsRequest request) {
        EcommerceStoreEntity store = storeService.requireStore(storeId);
        Set<String> itemIds = new LinkedHashSet<>();
        List<PendingPrice> pending = new ArrayList<>();
        for (BulkSaveStoreItemsRequest.Row row : request.items()) {
            if (!itemIds.add(row.itemId())) {
                throw new BadRequestException("Item appears more than once: " + row.itemId(), "STORE_ITEM_DUPLICATE");
            }
            pending.add(prepare(store, row.itemId(), row.toSaveRequest()));
        }
        pending.forEach(price -> write(store, price));
        return rowsFor(store, itemIds);
    }

    private record PendingPrice(ItemEntity item, StoreItemEntity existing, SaveStoreItemRequest request) {
    }

    private PendingPrice prepare(EcommerceStoreEntity store, String itemId, SaveStoreItemRequest request) {
        ItemEntity item = itemRepository.findById(itemId)
                .filter(found -> found.getTenantId().equals(store.getTenantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Item not found: " + itemId));
        StoreItemEntity existing = storeItemRepository.findByStoreIdAndItemId(store.getStoreId(), itemId).orElse(null);
        requireCurrentVersion(existing, request.version(), item.getSku());
        validatePrices(request, item.getSku());
        return new PendingPrice(item, existing, request);
    }

    private void write(EcommerceStoreEntity store, PendingPrice price) {
        StoreItemEntity storeItem = price.existing() != null
                ? price.existing()
                : StoreItemEntity.builder()
                        .tenantId(store.getTenantId())
                        .organizationId(store.getOrganizationId())
                        .storeId(store.getStoreId())
                        .itemId(price.item().getId())
                        .build();
        storeItem.setListed(Boolean.TRUE.equals(price.request().listed()));
        storeItem.setMrp(price.request().mrp());
        storeItem.setSellingPrice(price.request().sellingPrice());
        storeItemRepository.save(storeItem);
    }

    /** A null version means "never priced"; it conflicts if someone priced the item in the meantime. */
    private static void requireCurrentVersion(StoreItemEntity storeItem, Long version, String sku) {
        boolean stale = storeItem == null ? version != null : !Objects.equals(storeItem.getVersion(), version);
        if (stale) {
            throw new ConflictException(
                    sku + ": the price was changed by someone else. Reload and try again.", "OPTIMISTIC_LOCK");
        }
    }

    private static void validatePrices(SaveStoreItemRequest request, String sku) {
        BigDecimal mrp = request.mrp();
        BigDecimal sellingPrice = request.sellingPrice();
        if ((mrp == null) != (sellingPrice == null)) {
            throw new BadRequestException(sku + ": enter both MRP and selling price.", "STORE_ITEM_PRICE_REQUIRED");
        }
        if (Boolean.TRUE.equals(request.listed()) && mrp == null) {
            throw new BadRequestException(
                    sku + ": set MRP and selling price before listing the item.", "STORE_ITEM_PRICE_REQUIRED");
        }
        if (mrp != null && sellingPrice.compareTo(mrp) > 0) {
            throw new BadRequestException(sku + ": selling price cannot be more than MRP.", "SELLING_PRICE_ABOVE_MRP");
        }
    }

    private List<StoreItemResponse> rowsFor(EcommerceStoreEntity store, Collection<String> itemIds) {
        return storeItemRepository.findStoreItemRowsByItemIds(store.getStoreId(), store.getTenantId(), itemIds).stream()
                .map(row -> toResponse(store.getStoreId(), row))
                .toList();
    }

    private static String searchPattern(String search) {
        return StringUtils.hasText(search) ? "%" + search.trim().toLowerCase(Locale.ROOT) + "%" : "";
    }

    private static String listedFilter(Boolean listed) {
        if (listed == null) {
            return "ALL";
        }
        return listed ? "LISTED" : "UNLISTED";
    }

    private static StoreItemResponse toResponse(String storeId, StoreItemRow row) {
        ItemEntity item = row.item();
        ProductEntity product = row.product();
        CategoryEntity category = row.category();
        StoreItemEntity storeItem = row.storeItem();
        return new StoreItemResponse(
                storeId,
                item.getId(),
                product.getId(),
                product.getName(),
                product.getBrand(),
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                item.getSku(),
                item.getBarcode(),
                item.getVariantLabel(),
                item.getUnitOfMeasure(),
                item.getNetQuantity(),
                item.getImageUrl() != null ? item.getImageUrl() : product.getPrimaryImageUrl(),
                item.getStatus(),
                product.getStatus(),
                storeItem != null ? storeItem.getId() : null,
                storeItem != null && storeItem.isListed(),
                storeItem != null ? storeItem.getMrp() : null,
                storeItem != null ? storeItem.getSellingPrice() : null,
                storeItem != null ? storeItem.getUpdatedBy() : null,
                storeItem != null ? storeItem.getUpdatedDate() : null,
                storeItem != null ? storeItem.getVersion() : null
        );
    }
}
