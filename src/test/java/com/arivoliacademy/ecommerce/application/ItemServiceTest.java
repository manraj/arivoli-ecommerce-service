package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.SaveItemRequest;
import com.arivoliacademy.ecommerce.dto.response.ItemResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.MaanException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemServiceTest {

    private static final String TENANT = "t1";

    private final List<ProductEntity> products = new ArrayList<>();
    private final List<ItemEntity> items = new ArrayList<>();
    private ItemService itemService;

    @BeforeEach
    void setUp() {
        ProductRepository productRepository = mock(ProductRepository.class);
        ItemRepository itemRepository = mock(ItemRepository.class);

        when(productRepository.findById(anyString())).thenAnswer(invocation ->
                products.stream().filter(product -> product.getId().equals(invocation.getArgument(0))).findFirst());
        when(itemRepository.findById(anyString())).thenAnswer(invocation ->
                items.stream().filter(item -> item.getId().equals(invocation.getArgument(0))).findFirst());
        when(itemRepository.save(any(ItemEntity.class))).thenAnswer(invocation -> persist(invocation.getArgument(0)));
        when(itemRepository.findByProductIdOrderByCreatedDateAsc(anyString())).thenAnswer(invocation ->
                itemsOf(invocation.getArgument(0)));
        when(itemRepository.countByProductId(anyString())).thenAnswer(invocation ->
                (long) itemsOf(invocation.getArgument(0)).size());
        when(itemRepository.existsByProductIdAndVariantLabelIsNull(anyString())).thenAnswer(invocation ->
                itemsOf(invocation.getArgument(0)).stream().anyMatch(item -> item.getVariantLabel() == null));
        when(itemRepository.existsByTenantIdAndSkuIgnoreCase(anyString(), anyString())).thenAnswer(invocation ->
                items.stream().anyMatch(item -> item.getTenantId().equals(invocation.getArgument(0))
                        && item.getSku().equalsIgnoreCase(invocation.getArgument(1))));
        when(itemRepository.existsByTenantIdAndSkuIgnoreCaseAndIdNot(anyString(), anyString(), anyString())).thenAnswer(invocation ->
                items.stream().anyMatch(item -> item.getTenantId().equals(invocation.getArgument(0))
                        && item.getSku().equalsIgnoreCase(invocation.getArgument(1))
                        && !item.getId().equals(invocation.getArgument(2))));
        when(itemRepository.existsByTenantIdAndBarcode(anyString(), anyString())).thenAnswer(invocation ->
                items.stream().anyMatch(item -> item.getTenantId().equals(invocation.getArgument(0))
                        && Objects.equals(item.getBarcode(), invocation.getArgument(1))));
        when(itemRepository.existsByTenantIdAndBarcodeAndIdNot(anyString(), anyString(), anyString())).thenAnswer(invocation ->
                items.stream().anyMatch(item -> item.getTenantId().equals(invocation.getArgument(0))
                        && Objects.equals(item.getBarcode(), invocation.getArgument(1))
                        && !item.getId().equals(invocation.getArgument(2))));

        itemService = new ItemService(itemRepository, productRepository, new AccessGuard(), new CatalogEditPolicy());
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void storeAdminAddsVariantItemsAndRecordsOrigin() {
        ProductEntity basmati = product("unit-1");
        actAs(storeAdmin("unit-1"));

        ItemResponse oneKg = itemService.createItem(basmati.getId(), request("IG-BAS-1KG", "1 kg", null));
        itemService.createItem(basmati.getId(), request("IG-BAS-5KG", "5 kg", "8901234567890"));

        assertEquals(ItemStatus.ACTIVE, oneKg.status());
        assertEquals(TENANT, oneKg.tenantId());
        assertEquals("unit-1", oneKg.originStoreId());
        assertTrue(oneKg.canEdit());
        assertEquals(List.of("1 kg", "5 kg"),
                itemService.listProductItems(basmati.getId()).stream().map(ItemResponse::variantLabel).toList());
    }

    @Test
    void skuAndBarcodeAreUniquePerTenant() {
        ProductEntity basmati = product("unit-1");
        actAs(storeAdmin("unit-1"));
        ItemResponse oneKg = itemService.createItem(basmati.getId(), request("IG-BAS-1KG", "1 kg", "8901234567890"));

        assertErrorCode("SKU_EXISTS", ConflictException.class,
                () -> itemService.createItem(basmati.getId(), request("ig-bas-1kg", "5 kg", null)));
        assertErrorCode("BARCODE_EXISTS", ConflictException.class,
                () -> itemService.createItem(basmati.getId(), request("IG-BAS-5KG", "5 kg", "8901234567890")));

        ItemResponse renamed = itemService.updateItem(oneKg.id(), request("IG-BAS-1KG", "1 kg pack", "8901234567890"));
        assertEquals("1 kg pack", renamed.variantLabel());
    }

    @Test
    void variantLabelIsRequiredOnceTheProductHasTwoItems() {
        ProductEntity basmati = product("unit-1");
        actAs(storeAdmin("unit-1"));
        ItemResponse single = itemService.createItem(basmati.getId(), request("IG-BAS", null, null));

        assertErrorCode("ITEM_VARIANT_LABEL_REQUIRED", BadRequestException.class,
                () -> itemService.createItem(basmati.getId(), request("IG-BAS-5KG", "5 kg", null)));

        itemService.updateItem(single.id(), request("IG-BAS", "1 kg", null));
        ItemResponse fiveKg = itemService.createItem(basmati.getId(), request("IG-BAS-5KG", "5 kg", null));

        assertErrorCode("ITEM_VARIANT_LABEL_REQUIRED", BadRequestException.class,
                () -> itemService.createItem(basmati.getId(), request("IG-BAS-10KG", null, null)));
        assertErrorCode("ITEM_VARIANT_LABEL_REQUIRED", BadRequestException.class,
                () -> itemService.updateItem(fiveKg.id(), request("IG-BAS-5KG", " ", null)));
    }

    @Test
    void anotherStoreCanReadItemsButNotAddOrChangeThem() {
        ProductEntity basmati = product("unit-1");
        actAs(storeAdmin("unit-1"));
        ItemResponse oneKg = itemService.createItem(basmati.getId(), request("IG-BAS-1KG", "1 kg", null));

        actAs(storeAdmin("unit-2"));
        assertFalse(itemService.listProductItems(basmati.getId()).getFirst().canEdit());
        assertErrorCode("PRODUCT_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> itemService.createItem(basmati.getId(), request("IG-BAS-5KG", "5 kg", null)));
        assertErrorCode("ITEM_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> itemService.deactivateItem(oneKg.id()));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), TENANT, null, null));
        assertEquals(ItemStatus.INACTIVE, itemService.deactivateItem(oneKg.id()).status());
        assertEquals(ItemStatus.ACTIVE, itemService.activateItem(oneKg.id()).status());
    }

    @Test
    void otherTenantCannotReadItems() {
        ProductEntity basmati = product("unit-1");
        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), "t2", null, null));

        assertThrows(RuntimeException.class, () -> itemService.listProductItems(basmati.getId()));
    }

    private ProductEntity product(String originStoreId) {
        ProductEntity product = ProductEntity.builder()
                .id(UUID.randomUUID().toString())
                .tenantId(TENANT)
                .name("India Gate Basmati")
                .slug("india-gate-basmati")
                .status(ProductStatus.DRAFT)
                .originOrganizationId("o1")
                .originStoreId(originStoreId)
                .build();
        products.add(product);
        return product;
    }

    private ItemEntity persist(ItemEntity item) {
        if (item.getId() == null) {
            item.setId(UUID.randomUUID().toString());
            item.setVersion(0L);
            item.setCreatedDate(Instant.now().plusMillis(items.size()));
            items.add(item);
        } else {
            item.setVersion(item.getVersion() + 1);
        }
        return item;
    }

    private List<ItemEntity> itemsOf(String productId) {
        return items.stream().filter(item -> item.getProductId().equals(productId)).toList();
    }

    private static SaveItemRequest request(String sku, String variantLabel, String barcode) {
        return new SaveItemRequest(sku, barcode, variantLabel, UnitOfMeasure.KG, BigDecimal.ONE, null, null);
    }

    private static void assertErrorCode(String expectedCode, Class<? extends MaanException> type, Executable action) {
        MaanException exception = assertThrows(type, action);
        assertEquals(expectedCode, exception.getErrorCode());
    }

    private static void actAs(AuthenticatedUser user) {
        CurrentUserContext.set(user);
    }

    private static AuthenticatedUser storeAdmin(String unitId) {
        return user(Set.of(PlatformRoles.ORG_UNIT_ADMIN), TENANT, "o1", unitId);
    }

    private static AuthenticatedUser user(Set<String> roles, String tenantId, String organizationId, String unitId) {
        return new AuthenticatedUser(
                "u1", "user", "u@x.com", "User",
                roles,
                Set.of(EcommercePermissions.PRODUCT_ADMIN_VIEW, EcommercePermissions.PRODUCT_ADMIN_CREATE,
                        EcommercePermissions.PRODUCT_ADMIN_UPDATE),
                tenantId,
                organizationId,
                organizationId != null ? Set.of(organizationId) : Set.of(),
                unitId,
                unitId != null ? Set.of(unitId) : Set.of()
        );
    }
}
