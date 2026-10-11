package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.ReorderCategoryItem;
import com.arivoliacademy.ecommerce.dto.request.SaveCategoryRequest;
import com.arivoliacademy.ecommerce.dto.response.CategoryResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CategoryServiceTest {

    private static final String TENANT = "t1";
    private static final String MANAGE = EcommercePermissions.CATEGORY_ADMIN_MANAGE;

    private final List<CategoryEntity> stored = new ArrayList<>();
    private final Set<String> categoriesWithProducts = new HashSet<>();
    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);

        doAnswer(invocation -> stored.remove(invocation.<CategoryEntity>getArgument(0)))
                .when(categoryRepository).delete(any(CategoryEntity.class));
        when(categoryRepository.saveAllAndFlush(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepository.existsByCategory_Id(anyString())).thenAnswer(invocation ->
                categoriesWithProducts.contains(invocation.<String>getArgument(0)));

        when(categoryRepository.findByTenantIdIn(anyCollection())).thenAnswer(invocation -> {
            Collection<?> tenants = invocation.getArgument(0);
            return stored.stream().filter(category -> tenants.contains(category.getTenantId())).toList();
        });
        when(categoryRepository.findById(anyString())).thenAnswer(invocation ->
                stored.stream().filter(category -> category.getId().equals(invocation.getArgument(0))).findFirst());
        when(categoryRepository.existsByTenantIdAndSlug(anyString(), anyString())).thenAnswer(invocation ->
                stored.stream().anyMatch(category -> category.getTenantId().equals(invocation.getArgument(0))
                        && category.getSlug().equals(invocation.getArgument(1))));
        when(categoryRepository.existsByTenantIdAndSlugAndIdNot(anyString(), anyString(), anyString())).thenAnswer(invocation ->
                stored.stream().anyMatch(category -> category.getTenantId().equals(invocation.getArgument(0))
                        && category.getSlug().equals(invocation.getArgument(1))
                        && !category.getId().equals(invocation.getArgument(2))));
        when(categoryRepository.save(any(CategoryEntity.class))).thenAnswer(invocation -> persist(invocation.getArgument(0)));
        when(categoryRepository.saveAndFlush(any(CategoryEntity.class))).thenAnswer(invocation -> persist(invocation.getArgument(0)));
        when(productRepository.countByCategoryIds(anyCollection())).thenReturn(List.of());

        categoryService = new CategoryService(categoryRepository, productRepository, new AccessGuard(), new CatalogEditPolicy());
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void storeAdminBuildsThreeLevelsAndRecordsOrigin() {
        actAs(storeAdmin("o1"));

        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));
        CategoryResponse basmati = categoryService.createCategory(request("Basmati", rice.id()));

        assertEquals(3, basmati.depth());
        assertEquals("Groceries / Rice / Basmati", basmati.path());
        assertEquals("Rice", basmati.parentName());
        assertEquals(TENANT, basmati.tenantId());
        assertEquals("o1", basmati.originOrganizationId());
        assertEquals(CategoryStatus.ACTIVE, basmati.status());
        assertTrue(basmati.canEdit());
    }

    @Test
    void fourthLevelIsRejected() {
        actAs(storeAdmin("o1"));
        CategoryResponse level1 = categoryService.createCategory(request("Groceries", null));
        CategoryResponse level2 = categoryService.createCategory(request("Rice", level1.id()));
        CategoryResponse level3 = categoryService.createCategory(request("Basmati", level2.id()));

        assertErrorCode("CATEGORY_DEPTH_EXCEEDED", BadRequestException.class,
                () -> categoryService.createCategory(request("Aged Basmati", level3.id())));
    }

    @Test
    void duplicateSiblingNameIsRejectedCaseInsensitively() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        categoryService.createCategory(request("Rice", groceries.id()));

        assertErrorCode("CATEGORY_NAME_EXISTS", ConflictException.class,
                () -> categoryService.createCategory(request("  rice ", groceries.id())));
    }

    @Test
    void sameNameUnderDifferentParentsGetsUniqueSlug() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse organic = categoryService.createCategory(request("Organic", null));

        CategoryResponse first = categoryService.createCategory(request("Rice", groceries.id()));
        CategoryResponse second = categoryService.createCategory(request("Rice", organic.id()));

        assertEquals("rice", first.slug());
        assertEquals("rice-2", second.slug());
    }

    @Test
    void explicitDuplicateSlugIsRejected() {
        actAs(storeAdmin("o1"));
        categoryService.createCategory(request("Groceries", null));

        SaveCategoryRequest duplicate = new SaveCategoryRequest("Daily Needs", "groceries", null, null, null, null, null, null, null);
        assertErrorCode("CATEGORY_SLUG_EXISTS", ConflictException.class, () -> categoryService.createCategory(duplicate));
    }

    @Test
    void inactiveOrUnknownParentIsRejected() {
        actAs(storeAdmin("o1"));
        SaveCategoryRequest inactive = new SaveCategoryRequest("Seasonal", null, null, null, null, null, CategoryStatus.INACTIVE, null, null);
        CategoryResponse seasonal = categoryService.createCategory(inactive);

        assertErrorCode("CATEGORY_PARENT_INVALID", BadRequestException.class,
                () -> categoryService.createCategory(request("Mangoes", seasonal.id())));
        assertErrorCode("CATEGORY_PARENT_INVALID", BadRequestException.class,
                () -> categoryService.createCategory(request("Mangoes", "missing-id")));
    }

    @Test
    void childOfDeactivatedParentStaysEditable() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));
        categoryService.updateCategory(groceries.id(), new SaveCategoryRequest(
                "Groceries", null, null, null, null, null, CategoryStatus.INACTIVE, null, groceries.version()));

        CategoryResponse renamed = categoryService.updateCategory(rice.id(), new SaveCategoryRequest(
                "Rice & Grains", null, groceries.id(), null, null, null, null, null, rice.version()));

        assertEquals("Rice & Grains", renamed.name());
        assertEquals(groceries.id(), renamed.parentId());
    }

    @Test
    void deleteIsBlockedByChildrenOrProductsButLeafIsDeleted() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));
        CategoryResponse pulses = categoryService.createCategory(request("Pulses", groceries.id()));
        categoriesWithProducts.add(pulses.id());

        assertErrorCode("CATEGORY_IN_USE", ConflictException.class, () -> categoryService.deleteCategory(groceries.id()));
        assertErrorCode("CATEGORY_IN_USE", ConflictException.class, () -> categoryService.deleteCategory(pulses.id()));

        categoryService.deleteCategory(rice.id());
        assertTrue(stored.stream().noneMatch(category -> category.getId().equals(rice.id())));
    }

    @Test
    void deactivateAndActivateFollowGovernance() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        assertEquals(CategoryStatus.INACTIVE, categoryService.deactivateCategory(groceries.id()).status());
        assertEquals(CategoryStatus.ACTIVE, categoryService.activateCategory(groceries.id()).status());

        actAs(storeAdmin("o2"));
        assertErrorCode("CATEGORY_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> categoryService.deactivateCategory(groceries.id()));
        assertErrorCode("CATEGORY_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> categoryService.deleteCategory(groceries.id()));
    }

    @Test
    void reorderUpdatesSiblingsAndRejectsMixedParents() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse snacks = categoryService.createCategory(request("Snacks", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));

        List<CategoryResponse> reordered = categoryService.reorderCategories(List.of(
                new ReorderCategoryItem(groceries.id(), 20),
                new ReorderCategoryItem(snacks.id(), 10)));

        assertEquals(List.of("Snacks", "Groceries"), reordered.stream().map(CategoryResponse::name).toList());
        assertErrorCode("CATEGORY_REORDER_INVALID", BadRequestException.class, () -> categoryService.reorderCategories(List.of(
                new ReorderCategoryItem(groceries.id(), 1),
                new ReorderCategoryItem(rice.id(), 2))));
        assertErrorCode("VALIDATION_FAILED", BadRequestException.class, () -> categoryService.reorderCategories(List.of()));
    }

    @Test
    void movingUnderOwnDescendantIsRejected() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));

        SaveCategoryRequest move = new SaveCategoryRequest("Groceries", null, rice.id(), null, null, null, null, null, groceries.version());
        assertErrorCode("CATEGORY_CYCLE", BadRequestException.class, () -> categoryService.updateCategory(groceries.id(), move));
    }

    @Test
    void movingSubtreeBeyondMaxDepthIsRejected() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));
        CategoryResponse rice = categoryService.createCategory(request("Rice", groceries.id()));
        CategoryResponse snacks = categoryService.createCategory(request("Snacks", null));
        categoryService.createCategory(request("Chips", snacks.id()));

        SaveCategoryRequest move = new SaveCategoryRequest("Snacks", null, rice.id(), null, null, null, null, null, snacks.version());
        assertErrorCode("CATEGORY_DEPTH_EXCEEDED", BadRequestException.class, () -> categoryService.updateCategory(snacks.id(), move));
    }

    @Test
    void staleVersionIsRejected() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        SaveCategoryRequest stale = new SaveCategoryRequest("Groceries & Staples", null, null, null, null, null, null, null, 99L);
        assertErrorCode("OPTIMISTIC_LOCK", ConflictException.class, () -> categoryService.updateCategory(groceries.id(), stale));
    }

    @Test
    void anotherStoreCanReadButNotEdit() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        actAs(storeAdmin("o2"));
        assertFalse(categoryService.getCategory(groceries.id()).canEdit());
        SaveCategoryRequest rename = new SaveCategoryRequest("Grocery", null, null, null, null, null, null, null, groceries.version());
        assertErrorCode("CATEGORY_EDIT_NOT_ALLOWED", ForbiddenException.class,
                () -> categoryService.updateCategory(groceries.id(), rename));
    }

    @Test
    void tenantAdminEditsAnyCategoryAndCreatesWithoutOrigin() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), TENANT, null, null));
        assertTrue(categoryService.getCategory(groceries.id()).canEdit());
        CategoryResponse household = categoryService.createCategory(request("Household", null));
        assertNull(household.originOrganizationId());
    }

    @Test
    void staffCanViewButNeverEdits() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        actAs(new AuthenticatedUser("u2", "staff", "s@x.com", "Staff",
                Set.of(PlatformRoles.STAFF), Set.of(EcommercePermissions.CATEGORY_ADMIN_VIEW),
                TENANT, "o1", Set.of("o1"), "unit-1", Set.of("unit-1")));
        assertFalse(categoryService.getCategory(groceries.id()).canEdit());
    }

    @Test
    void sectionAdminCanViewButNotEditStoreCategories() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        actAs(user(Set.of(PlatformRoles.ORG_UNIT_ADMIN), TENANT, "o1", "unit-1"));
        assertFalse(categoryService.getCategory(groceries.id()).canEdit());
    }

    @Test
    void storeRoleWithoutStoreInSessionCannotCreate() {
        actAs(user(Set.of(PlatformRoles.ECOM_ADMIN), TENANT, null, null));

        assertThrows(MaanAccessDeniedException.class, () -> categoryService.createCategory(request("Groceries", null)));
    }

    @Test
    void otherTenantCannotReadCategory() {
        actAs(storeAdmin("o1"));
        CategoryResponse groceries = categoryService.createCategory(request("Groceries", null));

        actAs(user(Set.of(PlatformRoles.TENANT_ADMIN), "t2", null, null));
        assertThrows(RuntimeException.class, () -> categoryService.getCategory(groceries.id()));
    }

    private CategoryEntity persist(CategoryEntity category) {
        if (category.getId() == null) {
            category.setId(UUID.randomUUID().toString());
            category.setVersion(0L);
            stored.add(category);
        } else {
            category.setVersion(category.getVersion() + 1);
        }
        return category;
    }

    private static SaveCategoryRequest request(String name, String parentId) {
        return new SaveCategoryRequest(name, null, parentId, null, null, null, null, null, null);
    }

    private static void assertErrorCode(String expectedCode, Class<? extends MaanException> type, Executable action) {
        MaanException exception = assertThrows(type, action);
        assertEquals(expectedCode, exception.getErrorCode());
    }

    private static void actAs(AuthenticatedUser user) {
        CurrentUserContext.set(user);
    }

    private static AuthenticatedUser storeAdmin(String storeId) {
        return user(Set.of(PlatformRoles.ORG_ADMIN), TENANT, storeId, null);
    }

    private static AuthenticatedUser user(Set<String> roles, String tenantId, String organizationId, String unitId) {
        return new AuthenticatedUser(
                "u1", "user", "u@x.com", "User",
                roles,
                Set.of(EcommercePermissions.CATEGORY_ADMIN_VIEW, MANAGE),
                tenantId,
                organizationId,
                organizationId != null ? Set.of(organizationId) : Set.of(),
                unitId,
                unitId != null ? Set.of(unitId) : Set.of()
        );
    }
}
