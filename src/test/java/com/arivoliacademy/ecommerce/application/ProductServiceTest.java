package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductImageRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.ecommerce.dto.response.ProductResponse;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductServiceTest {

    private static final String TENANT = "t1";

    private final List<CategoryEntity> categories = new ArrayList<>();
    private final List<ProductEntity> products = new ArrayList<>();
    private final List<ItemEntity> items = new ArrayList<>();
    private ProductService productService;

    @BeforeEach
    void setUp() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        ProductImageRepository productImageRepository = mock(ProductImageRepository.class);
        ItemRepository itemRepository = mock(ItemRepository.class);
        when(itemRepository.countByProductIdAndStatus(anyString(), any(ItemStatus.class))).thenAnswer(invocation ->
                items.stream().filter(item -> item.getProductId().equals(invocation.getArgument(0))
                        && item.getStatus() == invocation.getArgument(1)).count());

        when(categoryRepository.findById(anyString())).thenAnswer(invocation ->
                categories.stream().filter(category -> category.getId().equals(invocation.getArgument(0))).findFirst());
        when(productRepository.findById(anyString())).thenAnswer(invocation ->
                products.stream().filter(product -> product.getId().equals(invocation.getArgument(0))).findFirst());
        when(productRepository.save(any(ProductEntity.class))).thenAnswer(invocation -> persist(invocation.getArgument(0)));
        when(productRepository.existsByTenantIdAndSlug(anyString(), anyString())).thenAnswer(invocation ->
                products.stream().anyMatch(product -> product.getTenantId().equals(invocation.getArgument(0))
                        && invocation.getArgument(1).equals(product.getSlug())));
        when(productRepository.existsByTenantIdAndSlugAndIdNot(anyString(), anyString(), anyString())).thenAnswer(invocation ->
                products.stream().anyMatch(product -> product.getTenantId().equals(invocation.getArgument(0))
                        && invocation.getArgument(1).equals(product.getSlug())
                        && !product.getId().equals(invocation.getArgument(2))));

        productService = new ProductService(
                productRepository, categoryRepository, productImageRepository, itemRepository,
                new AccessGuard(), new CatalogEditPolicy());
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void storeAdminCreatesTenantProductInSharedCategoryAndRecordsOrigin() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));

        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));

        assertEquals(TENANT, ponni.tenantId());
        assertEquals("ponni-rice", ponni.slug());
        assertEquals("Rice", ponni.category().name());
        assertEquals("o1", ponni.originOrganizationId());
        assertEquals("unit-1", ponni.originStoreId());
        assertEquals(ProductStatus.DRAFT, ponni.status());
        assertTrue(ponni.canEdit());
    }

    @Test
    void tenantAdminEditsAnyProductAndCreatesWithoutOrigin() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), TENANT, null, null));
        assertTrue(productService.getAdminProduct(ponni.id()).canEdit());
        ProductResponse renamed = productService.updateProduct(ponni.id(), request("Ponni Raw Rice", rice.getId()));
        assertEquals("ponni-raw-rice", renamed.slug());

        ProductResponse sonaMasoori = productService.createProduct(request("Sona Masoori", rice.getId()));
        assertNull(sonaMasoori.originOrganizationId());
        assertNull(sonaMasoori.originStoreId());
    }

    @Test
    void anotherStoreCanReadButNotChangeTheProduct() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));

        actAs(storeAdmin("unit-2"));
        assertFalse(productService.getAdminProduct(ponni.id()).canEdit());
        assertErrorCode("PRODUCT_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> productService.updateProduct(ponni.id(), request("Renamed", rice.getId())));
        assertErrorCode("PRODUCT_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> productService.deactivateProduct(ponni.id()));
    }

    @Test
    void categoryMustBelongToTheProductTenant() {
        CategoryEntity otherTenantRice = category("Rice", "t2");
        actAs(user(Set.of(PlatformRoles.SUPER_ADMIN), null, null, null));

        SaveProductRequest crossTenant = new SaveProductRequest(
                "Ponni Rice", null, null, null, null, otherTenantRice.getId(), TENANT, null, null, null);
        assertErrorCode("PRODUCT_CATEGORY_INVALID", BadRequestException.class, () -> productService.createProduct(crossTenant));

        ProductResponse derived = productService.createProduct(request("Ponni Rice", otherTenantRice.getId()));
        assertEquals("t2", derived.tenantId());
    }

    @Test
    void otherTenantCannotReadTheProduct() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), "t2", null, null));
        assertThrows(RuntimeException.class, () -> productService.getAdminProduct(ponni.id()));
    }

    @Test
    void slugIsUniquePerTenant() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        productService.createProduct(request("Ponni Rice", rice.getId()));

        assertErrorCode("PRODUCT_SLUG_EXISTS", ConflictException.class,
                () -> productService.createProduct(request("Ponni  Rice", rice.getId())));
    }

    @Test
    void activationRequiresPublishableFieldsAndAnActiveItem() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));

        assertErrorCode("PRODUCT_NOT_PUBLISHABLE", BadRequestException.class, () -> productService.activateProduct(ponni.id()));

        SaveProductRequest complete = completeRequest(rice.getId(), true);
        BadRequestException noItems = assertThrows(BadRequestException.class,
                () -> productService.updateProduct(ponni.id(), complete));
        assertEquals("Add at least one active item (SKU).", noItems.getMessage());

        item(ponni.id(), ItemStatus.INACTIVE);
        assertErrorCode("PRODUCT_NOT_PUBLISHABLE", BadRequestException.class, () -> productService.activateProduct(ponni.id()));

        item(ponni.id(), ItemStatus.ACTIVE);
        assertEquals(ProductStatus.ACTIVE, productService.updateProduct(ponni.id(), complete).status());
    }

    @Test
    void activationRequiresAnActiveCategoryButEditingAnActiveProductDoesNot() {
        CategoryEntity rice = category("Rice", TENANT);
        actAs(storeAdmin("unit-1"));
        ProductResponse ponni = productService.createProduct(request("Ponni Rice", rice.getId()));
        item(ponni.id(), ItemStatus.ACTIVE);
        productService.updateProduct(ponni.id(), completeRequest(rice.getId(), true));

        rice.setStatus(CategoryStatus.INACTIVE);
        SaveProductRequest edit = completeRequest(rice.getId(), null);
        assertEquals(ProductStatus.ACTIVE, productService.updateProduct(ponni.id(), edit).status());

        productService.deactivateProduct(ponni.id());
        BadRequestException inactiveCategory = assertThrows(BadRequestException.class,
                () -> productService.activateProduct(ponni.id()));
        assertEquals("Category must be active.", inactiveCategory.getMessage());
    }

    private void item(String productId, ItemStatus status) {
        items.add(ItemEntity.builder()
                .id(UUID.randomUUID().toString())
                .tenantId(TENANT)
                .productId(productId)
                .sku("SKU-" + items.size())
                .status(status)
                .build());
    }

    private static SaveProductRequest completeRequest(String categoryId, Boolean activate) {
        return new SaveProductRequest(
                "Ponni Rice", null, "Raja", null, "Aged ponni rice.", categoryId, null, "/products/ponni.webp", null, activate);
    }

    private CategoryEntity category(String name, String tenantId) {
        CategoryEntity category = CategoryEntity.builder()
                .id(UUID.randomUUID().toString())
                .tenantId(tenantId)
                .name(name)
                .slug(name.toLowerCase())
                .status(CategoryStatus.ACTIVE)
                .build();
        categories.add(category);
        return category;
    }

    private ProductEntity persist(ProductEntity product) {
        if (product.getId() == null) {
            product.setId(UUID.randomUUID().toString());
            product.setVersion(0L);
            products.add(product);
        } else {
            product.setVersion(product.getVersion() + 1);
        }
        return product;
    }

    private static SaveProductRequest request(String name, String categoryId) {
        return new SaveProductRequest(name, null, null, null, null, categoryId, null, null, null, null);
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
