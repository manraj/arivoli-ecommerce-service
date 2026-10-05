package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.ReorderCategoryItem;
import com.arivoliacademy.ecommerce.dto.request.SaveCategoryRequest;
import com.arivoliacademy.ecommerce.dto.response.CategoryResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Tenant-level category taxonomy (roadmap §6): business rules BR-1…BR-8, BR-10, BR-11 and edit governance D-4.
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    static final int MAX_DEPTH = 3;
    static final String ROOT_PARENT = "root";

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final int NAME_MIN_LENGTH = 2;
    private static final int NAME_MAX_LENGTH = 120;
    private static final int SLUG_MAX_LENGTH = 120;
    private static final int MAX_PAGE_SIZE = 200;
    private static final int MAX_AUTO_SLUG_SUFFIX = 50;
    private static final int MAX_SORT_ORDER = 100000;

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AccessGuard accessGuard;
    private final CatalogEditPolicy editPolicy;

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> listCategories(
            String tenantId, String search, CategoryStatus status, String parentId, String sort, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), resolveSort(sort));
        Specification<CategoryEntity> spec = tenantScopeSpec(tenantId).and(filterSpec(search, status, parentId));
        Page<CategoryEntity> result = categoryRepository.findAll(spec, pageable);
        CategoryCatalog catalog = loadCatalog(result.getContent().stream().map(CategoryEntity::getTenantId).toList());
        List<CategoryResponse> content = result.getContent().stream().map(category -> toResponse(category, catalog, null)).toList();
        return PageResponse.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategoryTree(String tenantId, CategoryStatus status) {
        List<CategoryEntity> categories = categoryRepository.findAll(tenantScopeSpec(tenantId));
        CategoryCatalog catalog = new CategoryCatalog(categories, countProducts(categories));
        return buildTree(null, catalog, status);
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(String categoryId) {
        CategoryEntity category = requireCategory(categoryId);
        return toResponse(category, loadCatalog(List.of(category.getTenantId())), null);
    }

    @Transactional
    public CategoryResponse createCategory(SaveCategoryRequest request) {
        String tenantId = resolveCreateTenantId(request.tenantId());
        // Store roles must have a store in the session so the category records which store owns it.
        accessGuard.requireActiveOrganizationUnitId();

        CategoryCatalog catalog = loadCatalog(List.of(tenantId));
        String name = normalizeName(request.name());
        CategoryEntity parent = resolveParent(request.parentId(), tenantId, catalog, null);
        int depth = parent == null ? 1 : catalog.depth(parent) + 1;
        if (depth > MAX_DEPTH) {
            throw depthExceeded();
        }
        requireUniqueSiblingName(catalog, tenantId, parent != null ? parent.getId() : null, name, null);

        CategoryEntity category = CategoryEntity.builder()
                .tenantId(tenantId)
                .parentId(parent != null ? parent.getId() : null)
                .name(name)
                .slug(resolveSlug(request.slug(), name, tenantId, null))
                .description(blankToNull(request.description()))
                .imageUrl(blankToNull(request.imageUrl()))
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .status(request.status() != null ? request.status() : CategoryStatus.ACTIVE)
                .originOrganizationId(editPolicy.originOrganizationIdForCreate())
                .originStoreId(editPolicy.originStoreIdForCreate())
                .build();
        CategoryEntity saved = categoryRepository.save(category);
        return toResponse(saved, loadCatalog(List.of(tenantId)), null);
    }

    @Transactional
    public CategoryResponse updateCategory(String categoryId, SaveCategoryRequest request) {
        CategoryEntity category = requireCategory(categoryId);
        requireEditable(category);
        if (request.version() == null) {
            throw new BadRequestException("version is required when updating a category.", "VALIDATION_FAILED");
        }
        if (!Objects.equals(category.getVersion(), request.version())) {
            throw new ConflictException("Category was updated by someone else. Reload and try again.", "OPTIMISTIC_LOCK");
        }

        String tenantId = category.getTenantId();
        CategoryCatalog catalog = loadCatalog(List.of(tenantId));
        String name = normalizeName(request.name());
        CategoryEntity parent = resolveParent(request.parentId(), tenantId, catalog, category.getParentId());
        String parentId = parent != null ? parent.getId() : null;
        if (!Objects.equals(parentId, category.getParentId())) {
            requireValidMove(category, parent, catalog);
        }
        requireUniqueSiblingName(catalog, tenantId, parentId, name, category.getId());

        category.setParentId(parentId);
        category.setName(name);
        category.setSlug(resolveSlug(request.slug(), name, tenantId, category.getId()));
        category.setDescription(blankToNull(request.description()));
        category.setImageUrl(blankToNull(request.imageUrl()));
        category.setSortOrder(request.sortOrder() != null ? request.sortOrder() : category.getSortOrder());
        if (request.status() != null) {
            category.setStatus(request.status());
        }
        CategoryEntity saved = categoryRepository.saveAndFlush(category);
        return toResponse(saved, loadCatalog(List.of(tenantId)), null);
    }

    @Transactional
    public CategoryResponse activateCategory(String categoryId) {
        return changeStatus(categoryId, CategoryStatus.ACTIVE);
    }

    /** BR-8: always allowed; children keep their own status and are hidden on the storefront through the parent. */
    @Transactional
    public CategoryResponse deactivateCategory(String categoryId) {
        return changeStatus(categoryId, CategoryStatus.INACTIVE);
    }

    /** BR-7: only unused categories (no subcategories, no products of any status) can be deleted. */
    @Transactional
    public void deleteCategory(String categoryId) {
        CategoryEntity category = requireCategory(categoryId);
        requireEditable(category);
        CategoryCatalog catalog = loadCatalog(List.of(category.getTenantId()));
        if (!catalog.children(category.getId()).isEmpty() || productRepository.existsByCategory_Id(category.getId())) {
            throw new ConflictException(
                    "Category \"" + category.getName() + "\" still has subcategories or products. Move or delete them first.",
                    "CATEGORY_IN_USE");
        }
        categoryRepository.delete(category);
    }

    /**
     * Sets {@code sortOrder} for siblings in one transaction. Every id must share the same parent and tenant;
     * governance (D-4) applies only to categories whose position actually changes.
     */
    @Transactional
    public List<CategoryResponse> reorderCategories(List<ReorderCategoryItem> items) {
        if (items == null || items.isEmpty() || items.size() > MAX_PAGE_SIZE) {
            throw new BadRequestException("Send between 1 and " + MAX_PAGE_SIZE + " categories to reorder.", "VALIDATION_FAILED");
        }
        Map<String, Integer> sortOrderById = new LinkedHashMap<>();
        for (ReorderCategoryItem item : items) {
            if (item == null || !StringUtils.hasText(item.id()) || item.sortOrder() == null
                    || item.sortOrder() < 0 || item.sortOrder() > MAX_SORT_ORDER) {
                throw new BadRequestException(
                        "Each item needs an id and a sortOrder from 0 to " + MAX_SORT_ORDER + ".", "VALIDATION_FAILED");
            }
            if (sortOrderById.put(item.id().trim(), item.sortOrder()) != null) {
                throw new BadRequestException("Each category can appear only once.", "VALIDATION_FAILED");
            }
        }

        List<CategoryEntity> categories = sortOrderById.keySet().stream().map(this::requireCategory).toList();
        CategoryEntity first = categories.getFirst();
        boolean sameGroup = categories.stream().allMatch(category ->
                category.getTenantId().equals(first.getTenantId())
                        && Objects.equals(category.getParentId(), first.getParentId()));
        if (!sameGroup) {
            throw new BadRequestException("Only categories with the same parent can be reordered together.", "CATEGORY_REORDER_INVALID");
        }

        for (CategoryEntity category : categories) {
            int sortOrder = sortOrderById.get(category.getId());
            if (category.getSortOrder() != sortOrder) {
                requireEditable(category);
                category.setSortOrder(sortOrder);
            }
        }
        categoryRepository.saveAllAndFlush(categories);

        CategoryCatalog catalog = loadCatalog(List.of(first.getTenantId()));
        return categories.stream()
                .sorted(Comparator.comparingInt(CategoryEntity::getSortOrder).thenComparing(CategoryEntity::getName, String.CASE_INSENSITIVE_ORDER))
                .map(category -> toResponse(category, catalog, null))
                .toList();
    }

    private CategoryResponse changeStatus(String categoryId, CategoryStatus status) {
        CategoryEntity category = requireCategory(categoryId);
        requireEditable(category);
        if (category.getStatus() != status) {
            category.setStatus(status);
            category = categoryRepository.saveAndFlush(category);
        }
        return toResponse(category, loadCatalog(List.of(category.getTenantId())), null);
    }

    private CategoryEntity requireCategory(String categoryId) {
        CategoryEntity category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        accessGuard.requireTenant(category.getTenantId());
        return category;
    }

    private void requireEditable(CategoryEntity category) {
        if (!canEdit(category)) {
            throw new ForbiddenException(
                    "This category was created by another store or organization and cannot be changed here.",
                    "CATEGORY_EDIT_NOT_ALLOWED");
        }
    }

    private boolean canEdit(CategoryEntity category) {
        return editPolicy.canEdit(
                category.getTenantId(),
                category.getOriginOrganizationId(),
                category.getOriginStoreId(),
                EcommercePermissions.CATEGORY_ADMIN_MANAGE);
    }

    private String resolveCreateTenantId(String requestedTenantId) {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasRole(PlatformRoles.SUPER_ADMIN)) {
            if (!StringUtils.hasText(requestedTenantId) && !StringUtils.hasText(user.tenantId())) {
                throw new BadRequestException("tenantId is required when no tenant is active.", "VALIDATION_FAILED");
            }
            return accessGuard.resolveTenantIdForWrite(requestedTenantId);
        }
        return accessGuard.resolveTenantIdForWrite(null);
    }

    /**
     * BR-4: the parent must exist in the same tenant and be ACTIVE. The ACTIVE rule is skipped when the parent is
     * unchanged ({@code currentParentId}) so children of a deactivated category stay editable.
     */
    private CategoryEntity resolveParent(String parentId, String tenantId, CategoryCatalog catalog, String currentParentId) {
        if (!StringUtils.hasText(parentId)) {
            return null;
        }
        CategoryEntity parent = catalog.byId(parentId.trim());
        if (parent == null || !parent.getTenantId().equals(tenantId)) {
            throw new BadRequestException("Parent category was not found in this tenant.", "CATEGORY_PARENT_INVALID");
        }
        if (parent.getStatus() != CategoryStatus.ACTIVE && !parent.getId().equals(currentParentId)) {
            throw new BadRequestException("Parent category must be active.", "CATEGORY_PARENT_INVALID");
        }
        return parent;
    }

    /** BR-5 and BR-6 when an existing category (with its subtree) moves to another parent. */
    private void requireValidMove(CategoryEntity category, CategoryEntity newParent, CategoryCatalog catalog) {
        if (newParent != null && catalog.isSelfOrDescendant(newParent, category.getId())) {
            throw new BadRequestException("A category cannot be moved under itself or its subcategories.", "CATEGORY_CYCLE");
        }
        int newDepth = newParent == null ? 1 : catalog.depth(newParent) + 1;
        if (newDepth + catalog.subtreeHeight(category) - 1 > MAX_DEPTH) {
            throw depthExceeded();
        }
    }

    /** BR-2: names are unique (case-insensitive) among siblings of the same tenant. */
    private void requireUniqueSiblingName(
            CategoryCatalog catalog, String tenantId, String parentId, String name, String excludeId
    ) {
        boolean exists = catalog.children(parentId).stream()
                .filter(sibling -> sibling.getTenantId().equals(tenantId))
                .filter(sibling -> !sibling.getId().equals(excludeId))
                .anyMatch(sibling -> sibling.getName().equalsIgnoreCase(name));
        if (exists) {
            throw new ConflictException("A category named \"" + name + "\" already exists at this level.", "CATEGORY_NAME_EXISTS");
        }
    }

    /** BR-1 on the trimmed value (bean validation only sees the raw input). */
    private static String normalizeName(String rawName) {
        String name = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (name.length() < NAME_MIN_LENGTH || name.length() > NAME_MAX_LENGTH) {
            throw new BadRequestException(
                    "Category name must be " + NAME_MIN_LENGTH + "–" + NAME_MAX_LENGTH + " characters.", "VALIDATION_FAILED");
        }
        return name;
    }

    /**
     * BR-3: an explicit slug must be valid and unused (409). A slug generated from the name gets a numeric
     * suffix instead, because the same name may legitimately appear under different parents.
     */
    private String resolveSlug(String requestedSlug, String name, String tenantId, String excludeId) {
        if (StringUtils.hasText(requestedSlug)) {
            String slug = requestedSlug.trim().toLowerCase(Locale.ROOT);
            validateSlugFormat(slug);
            if (slugTaken(tenantId, slug, excludeId)) {
                throw new ConflictException("Category slug is already in use: " + slug, "CATEGORY_SLUG_EXISTS");
            }
            return slug;
        }
        String base = SlugUtils.slugify(name);
        if (base.isEmpty()) {
            throw new BadRequestException(
                    "Enter a slug using English letters or numbers; it cannot be generated from this name.",
                    "CATEGORY_SLUG_INVALID");
        }
        base = trimSlug(base, SLUG_MAX_LENGTH);
        if (!slugTaken(tenantId, base, excludeId)) {
            return base;
        }
        for (int suffix = 2; suffix <= MAX_AUTO_SLUG_SUFFIX; suffix++) {
            String tail = "-" + suffix;
            String candidate = trimSlug(base, SLUG_MAX_LENGTH - tail.length()) + tail;
            if (!slugTaken(tenantId, candidate, excludeId)) {
                return candidate;
            }
        }
        throw new ConflictException("Category slug is already in use: " + base, "CATEGORY_SLUG_EXISTS");
    }

    private static void validateSlugFormat(String slug) {
        if (slug.length() > SLUG_MAX_LENGTH || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new BadRequestException(
                    "Category slug must use lowercase letters, numbers and single hyphens (max 120 chars).",
                    "CATEGORY_SLUG_INVALID");
        }
    }

    private static String trimSlug(String slug, int maxLength) {
        String trimmed = slug.length() > maxLength ? slug.substring(0, maxLength) : slug;
        return trimmed.replaceAll("-+$", "");
    }

    private boolean slugTaken(String tenantId, String slug, String excludeId) {
        return excludeId == null
                ? categoryRepository.existsByTenantIdAndSlug(tenantId, slug)
                : categoryRepository.existsByTenantIdAndSlugAndIdNot(tenantId, slug, excludeId);
    }

    private static BadRequestException depthExceeded() {
        return new BadRequestException(
                "Categories can be at most " + MAX_DEPTH + " levels deep (Department → Category → Subcategory).",
                "CATEGORY_DEPTH_EXCEEDED");
    }

    /** SUPER_ADMIN: every tenant unless {@code tenantId} is given; everyone else: their own tenant. */
    private Specification<CategoryEntity> tenantScopeSpec(String requestedTenantId) {
        String tenantFilter = accessGuard.resolveTenantFilter(requestedTenantId);
        return (root, query, cb) -> tenantFilter == null ? cb.conjunction() : cb.equal(root.get("tenantId"), tenantFilter);
    }

    private static Specification<CategoryEntity> filterSpec(String search, CategoryStatus status, String parentId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(search)) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("slug")), pattern)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (ROOT_PARENT.equalsIgnoreCase(parentId)) {
                predicates.add(cb.isNull(root.get("parentId")));
            } else if (StringUtils.hasText(parentId)) {
                predicates.add(cb.equal(root.get("parentId"), parentId.trim()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Sort resolveSort(String sort) {
        return switch (sort != null ? sort : "sortOrder") {
            case "name" -> Sort.by("name");
            case "updatedDate" -> Sort.by(Sort.Direction.DESC, "updatedDate");
            default -> Sort.by("sortOrder").and(Sort.by("name"));
        };
    }

    private CategoryCatalog loadCatalog(Collection<String> tenantIds) {
        Set<String> distinctTenants = Set.copyOf(tenantIds);
        if (distinctTenants.isEmpty()) {
            return new CategoryCatalog(List.of(), Map.of());
        }
        List<CategoryEntity> categories = categoryRepository.findByTenantIdIn(distinctTenants);
        return new CategoryCatalog(categories, countProducts(categories));
    }

    private Map<String, Long> countProducts(List<CategoryEntity> categories) {
        if (categories.isEmpty()) {
            return Map.of();
        }
        List<String> ids = categories.stream().map(CategoryEntity::getId).toList();
        return productRepository.countByCategoryIds(ids).stream()
                .collect(Collectors.toMap(row -> (String) row[0], row -> (Long) row[1]));
    }

    private List<CategoryResponse> buildTree(String parentId, CategoryCatalog catalog, CategoryStatus status) {
        return catalog.children(parentId).stream()
                .filter(category -> status == null || category.getStatus() == status)
                .sorted(Comparator.comparingInt(CategoryEntity::getSortOrder).thenComparing(CategoryEntity::getName, String.CASE_INSENSITIVE_ORDER))
                .map(category -> toResponse(category, catalog, buildTree(category.getId(), catalog, status)))
                .toList();
    }

    private CategoryResponse toResponse(CategoryEntity category, CategoryCatalog catalog, List<CategoryResponse> children) {
        CategoryEntity parent = category.getParentId() != null ? catalog.byId(category.getParentId()) : null;
        return new CategoryResponse(
                category.getId(),
                category.getTenantId(),
                category.getParentId(),
                parent != null ? parent.getName() : null,
                category.getName(),
                category.getSlug(),
                catalog.path(category),
                catalog.depth(category),
                category.getDescription(),
                category.getImageUrl(),
                category.getSortOrder(),
                category.getStatus(),
                catalog.children(category.getId()).size(),
                catalog.productCount(category.getId()),
                category.getOriginOrganizationId(),
                category.getOriginStoreId(),
                canEdit(category),
                category.getCreatedBy(),
                category.getCreatedDate(),
                category.getUpdatedBy(),
                category.getUpdatedDate(),
                category.getVersion(),
                children
        );
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
