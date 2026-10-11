package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommerceAuditingConfig;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.EcommerceStoreEntity;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.StoreStatus;
import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;
import com.arivoliacademy.ecommerce.domain.repository.EcommerceStoreRepository;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.domain.repository.StoreItemRepository;
import com.arivoliacademy.ecommerce.dto.request.BulkSaveStoreItemsRequest;
import com.arivoliacademy.ecommerce.dto.request.SaveStoreItemRequest;
import com.arivoliacademy.ecommerce.dto.response.StoreItemResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.MaanException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.exception.MaanAccessDeniedException;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Store pricing (Slice 4.1) against the real Flyway schema (H2 in PostgreSQL mode). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:store_item_service;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
@Import(StoreItemServiceTest.AuditingTestConfig.class)
class StoreItemServiceTest {

    private static final String TENANT = "t1";
    private static final String STORE = "o1";
    private static final String OTHER_STORE = "o2";

    @TestConfiguration
    @EnableJpaAuditing(auditorAwareRef = "maanAuditorAware")
    @Import(EcommerceAuditingConfig.class)
    static class AuditingTestConfig {
    }

    @Autowired
    private EcommerceStoreRepository storeRepository;
    @Autowired
    private StoreItemRepository storeItemRepository;
    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private ProductRepository productRepository;

    private StoreItemService storeItemService;
    private ItemEntity ponniOneKg;
    private ItemEntity ponniFiveKg;
    private ItemEntity otherTenantItem;

    @BeforeEach
    void setUp() {
        storeItemService = new StoreItemService(
                new StoreService(storeRepository, new AccessGuard()), storeItemRepository, itemRepository);

        store(STORE, "sri-raja");
        store(OTHER_STORE, "sri-raja-west");
        ProductEntity ponni = product(TENANT, "Ponni Rice");
        ponniOneKg = item(ponni, "PONNI-1KG", "1 kg");
        ponniFiveKg = item(ponni, "PONNI-5KG", "5 kg");
        otherTenantItem = item(product("t2", "Other Tenant Rice"), "OTHER-1KG", null);

        actAs(storeUser(STORE));
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void storeAdminSeesEveryTenantItemAndPricesOne() {
        List<StoreItemResponse> before = list(null, null);
        assertEquals(List.of("PONNI-1KG", "PONNI-5KG"), skus(before));
        assertTrue(before.stream().allMatch(row -> !row.listed() && row.mrp() == null && row.version() == null));

        StoreItemResponse priced = storeItemService.saveStoreItem(
                STORE, ponniFiveKg.getId(), price(true, "450", "420", null));

        assertTrue(priced.listed());
        assertEquals(0, new BigDecimal("450").compareTo(priced.mrp()));
        assertEquals(0, new BigDecimal("420").compareTo(priced.sellingPrice()));
        assertEquals("Ponni Rice", priced.productName());
        assertEquals(0L, priced.version());

        assertEquals(List.of("PONNI-5KG"), skus(list(null, true)));
        assertEquals(List.of("PONNI-1KG"), skus(list(null, false)));
        assertEquals(List.of("PONNI-5KG"), skus(list("5 kg", null)));
    }

    @Test
    void pricesAreScopedToTheStore() {
        storeItemService.saveStoreItem(STORE, ponniFiveKg.getId(), price(true, "450", "420", null));

        actAs(storeUser(OTHER_STORE));
        assertThrows(MaanAccessDeniedException.class,
                () -> storeItemService.saveStoreItem(STORE, ponniOneKg.getId(), price(true, "60", "55", null)));
        assertThrows(MaanAccessDeniedException.class, () -> list(null, null));
        assertTrue(storeItemService.listStoreItems(OTHER_STORE, null, null, null, 0, 50).content().stream()
                .noneMatch(StoreItemResponse::listed));

        actAs(user(Set.of(PlatformRoles.ORG_UNIT_ADMIN), STORE, "section-1"));
        assertEquals(List.of("PONNI-5KG"), skus(list(null, true)));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), null, null));
        assertEquals(List.of("PONNI-5KG"), skus(list(null, true)));
    }

    @Test
    void pricingRulesFollowD7() {
        String itemId = ponniFiveKg.getId();

        assertErrorCode("SELLING_PRICE_ABOVE_MRP", BadRequestException.class,
                () -> storeItemService.saveStoreItem(STORE, itemId, price(true, "420", "450", null)));
        assertErrorCode("STORE_ITEM_PRICE_REQUIRED", BadRequestException.class,
                () -> storeItemService.saveStoreItem(STORE, itemId, price(true, null, null, null)));
        assertErrorCode("STORE_ITEM_PRICE_REQUIRED", BadRequestException.class,
                () -> storeItemService.saveStoreItem(STORE, itemId, price(false, "450", null, null)));
        assertThrows(RuntimeException.class,
                () -> storeItemService.saveStoreItem(STORE, otherTenantItem.getId(), price(false, null, null, null)));

        StoreItemResponse unlisted = storeItemService.saveStoreItem(STORE, itemId, price(false, "450", "450", null));
        assertFalse(unlisted.listed());
    }

    @Test
    void staleVersionIsRejected() {
        String itemId = ponniFiveKg.getId();
        StoreItemResponse first = storeItemService.saveStoreItem(STORE, itemId, price(true, "450", "420", null));

        assertErrorCode("OPTIMISTIC_LOCK", ConflictException.class,
                () -> storeItemService.saveStoreItem(STORE, itemId, price(true, "450", "400", null)));

        StoreItemResponse second = storeItemService.saveStoreItem(STORE, itemId, price(true, "450", "400", first.version()));
        assertEquals(0, new BigDecimal("400").compareTo(second.sellingPrice()));
        assertEquals(first.version() + 1, second.version());
    }

    @Test
    void bulkUpdateIsAllOrNothing() {
        BulkSaveStoreItemsRequest invalid = new BulkSaveStoreItemsRequest(List.of(
                row(ponniOneKg, true, "60", "55"),
                row(ponniFiveKg, true, "420", "450")));
        assertErrorCode("SELLING_PRICE_ABOVE_MRP", BadRequestException.class,
                () -> storeItemService.saveStoreItems(STORE, invalid));
        assertTrue(storeItemRepository.findByStoreIdAndItemId(STORE, ponniOneKg.getId()).isEmpty());

        BulkSaveStoreItemsRequest duplicate = new BulkSaveStoreItemsRequest(List.of(
                row(ponniOneKg, true, "60", "55"),
                row(ponniOneKg, true, "60", "50")));
        assertErrorCode("STORE_ITEM_DUPLICATE", BadRequestException.class,
                () -> storeItemService.saveStoreItems(STORE, duplicate));

        List<StoreItemResponse> saved = storeItemService.saveStoreItems(STORE, new BulkSaveStoreItemsRequest(List.of(
                row(ponniOneKg, true, "60", "55"),
                row(ponniFiveKg, false, "450", "420"))));
        assertEquals(List.of("PONNI-1KG", "PONNI-5KG"), skus(saved));
        assertEquals(List.of("PONNI-1KG"), skus(list(null, true)));
        StoreItemResponse fiveKg = saved.get(1);
        assertFalse(fiveKg.listed());
        assertEquals(0, new BigDecimal("420").compareTo(fiveKg.sellingPrice()));
    }

    private List<StoreItemResponse> list(String search, Boolean listed) {
        return storeItemService.listStoreItems(STORE, search, null, listed, 0, 50).content();
    }

    private static List<String> skus(List<StoreItemResponse> rows) {
        return rows.stream().map(StoreItemResponse::sku).toList();
    }

    private static SaveStoreItemRequest price(boolean listed, String mrp, String sellingPrice, Long version) {
        return new SaveStoreItemRequest(listed, decimal(mrp), decimal(sellingPrice), version);
    }

    private static BulkSaveStoreItemsRequest.Row row(ItemEntity item, boolean listed, String mrp, String sellingPrice) {
        return new BulkSaveStoreItemsRequest.Row(item.getId(), listed, decimal(mrp), decimal(sellingPrice), null);
    }

    private static BigDecimal decimal(String value) {
        return value != null ? new BigDecimal(value) : null;
    }

    private void store(String storeId, String slug) {
        storeRepository.saveAndFlush(EcommerceStoreEntity.builder()
                .storeId(storeId)
                .tenantId(TENANT)
                .slug(slug)
                .displayName(slug)
                .status(StoreStatus.OPEN)
                .minOrderAmount(BigDecimal.ZERO)
                .deliveryFee(BigDecimal.ZERO)
                .codEnabled(true)
                .build());
    }

    private ProductEntity product(String tenantId, String name) {
        return productRepository.saveAndFlush(ProductEntity.builder()
                .tenantId(tenantId)
                .name(name)
                .slug(name.toLowerCase().replace(' ', '-'))
                .status(ProductStatus.ACTIVE)
                .build());
    }

    private ItemEntity item(ProductEntity product, String sku, String variantLabel) {
        return itemRepository.saveAndFlush(ItemEntity.builder()
                .tenantId(product.getTenantId())
                .productId(product.getId())
                .sku(sku)
                .variantLabel(variantLabel)
                .unitOfMeasure(UnitOfMeasure.KG)
                .netQuantity(BigDecimal.ONE)
                .status(ItemStatus.ACTIVE)
                .build());
    }

    private static void assertErrorCode(String expectedCode, Class<? extends MaanException> type, Executable action) {
        MaanException exception = assertThrows(type, action);
        assertEquals(expectedCode, exception.getErrorCode());
    }

    private static void actAs(AuthenticatedUser user) {
        CurrentUserContext.set(user);
    }

    private static AuthenticatedUser storeUser(String storeId) {
        return user(Set.of(PlatformRoles.ORG_ADMIN), storeId, null);
    }

    private static AuthenticatedUser user(Set<String> roles, String organizationId, String unitId) {
        return new AuthenticatedUser(
                "u1", "user", "u@x.com", "User",
                roles,
                Set.of(EcommercePermissions.PRICING_ADMIN_VIEW, EcommercePermissions.PRICING_ADMIN_UPDATE),
                TENANT,
                organizationId,
                organizationId != null ? Set.of(organizationId) : Set.of(),
                unitId,
                unitId != null ? Set.of(unitId) : Set.of()
        );
    }
}
