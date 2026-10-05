package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductImageEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductImageRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.ProductImageRequest;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.ecommerce.dto.response.CategorySummaryResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductImageResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductListItemResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductPageResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tenant-level product catalog (roadmap D-2, §4.3): every store of the tenant reads the same products, while edits
 * follow the origin-based governance in D-4. Sellable units are items (see {@link ItemService}); price and stock are
 * store-level (Phases 4–5).
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductImageRepository productImageRepository;
    private final ItemRepository itemRepository;
    private final AccessGuard accessGuard;
    private final CatalogEditPolicy editPolicy;

    @Transactional(readOnly = true)
    public ProductPageResponse listAdminProducts(
            String tenantId,
            int page,
            int size,
            String sortField,
            String sortDirection,
            String search,
            ProductStatus status,
            String categoryId
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), resolveSort(sortField, sortDirection));
        Specification<ProductEntity> spec = tenantScopeSpec(tenantId).and(buildAdminFilterSpec(search, status, categoryId));
        Page<ProductEntity> result = productRepository.findAll(spec, pageable);
        Map<String, Long> itemCounts = itemCountsByProduct(result.getContent());
        List<ProductListItemResponse> items = result.getContent().stream()
                .map(product -> toListItem(product, itemCounts.getOrDefault(product.getId(), 0L)))
                .toList();
        return new ProductPageResponse(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ProductResponse getAdminProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        return toResponse(product, canEdit(product));
    }

    @Transactional
    public ProductResponse createProduct(SaveProductRequest request) {
        CategoryEntity category = findCategory(request.categoryId());
        String tenantId = resolveCreateTenantId(request.tenantId(), category);
        // Store roles must have a store in the session so the product records which store owns it.
        accessGuard.requireActiveOrganizationUnitId();

        ProductEntity product = new ProductEntity();
        product.setTenantId(tenantId);
        product.setOriginOrganizationId(editPolicy.originOrganizationIdForCreate());
        product.setOriginStoreId(editPolicy.originStoreIdForCreate());
        applyRequest(product, request, category);
        if (Boolean.TRUE.equals(request.activate())) {
            // A new product has no items yet, so this reports every missing requirement at once.
            ProductPublishValidator.validateForActive(product, 0);
            product.setStatus(ProductStatus.ACTIVE);
        } else {
            product.setStatus(ProductStatus.DRAFT);
        }
        requireUniqueSlug(product);
        ProductEntity saved = productRepository.save(product);
        saveGalleryImages(saved, request.galleryImages());
        return toResponse(requireProduct(saved.getId()), true);
    }

    @Transactional
    public ProductResponse updateProduct(String productId, SaveProductRequest request) {
        ProductEntity product = requireProduct(productId);
        requireEditable(product);
        CategoryEntity category = findCategory(request.categoryId());
        if (request.activate() == null) {
            ProductPublishValidator.validateActiveUpdate(product, request, category);
        }
        applyRequest(product, request, category);
        if (Boolean.TRUE.equals(request.activate())) {
            ProductPublishValidator.validateForActive(product, activeItemCount(product));
            product.setStatus(ProductStatus.ACTIVE);
        } else if (Boolean.FALSE.equals(request.activate())) {
            product.setStatus(ProductStatus.INACTIVE);
        }
        requireUniqueSlug(product);
        ProductEntity saved = productRepository.save(product);
        productImageRepository.deleteByProductId(saved.getId());
        saveGalleryImages(saved, request.galleryImages());
        return toResponse(requireProduct(saved.getId()), true);
    }

    @Transactional
    public ProductResponse activateProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        requireEditable(product);
        ProductPublishValidator.validateForActive(product, activeItemCount(product));
        product.setStatus(ProductStatus.ACTIVE);
        return toResponse(productRepository.save(product), true);
    }

    @Transactional
    public ProductResponse deactivateProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        requireEditable(product);
        product.setStatus(ProductStatus.INACTIVE);
        return toResponse(productRepository.save(product), true);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listStorefrontProducts() {
        Specification<ProductEntity> spec = (root, query, cb) -> cb.equal(root.get("status"), ProductStatus.ACTIVE);
        return productRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "updatedDate")).stream()
                .map(product -> toResponse(product, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getStorefrontProduct(String productId) {
        ProductEntity product = productRepository.findByIdAndStatus(productId, ProductStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        return toResponse(product, false);
    }

    private void applyRequest(ProductEntity product, SaveProductRequest request, CategoryEntity category) {
        if (category != null && !category.getTenantId().equals(product.getTenantId())) {
            throw new BadRequestException("Category does not belong to the product's tenant.", "PRODUCT_CATEGORY_INVALID");
        }
        product.setName(request.name().trim());
        String slug = StringUtils.hasText(request.slug())
                ? SlugUtils.slugify(request.slug())
                : SlugUtils.slugify(request.name());
        product.setSlug(slug.isBlank() ? null : slug);
        product.setBrand(blankToNull(request.brand()));
        product.setShortDescription(blankToNull(request.shortDescription()));
        product.setDescription(blankToNull(request.description()));
        product.setPrimaryImageUrl(blankToNull(request.primaryImageUrl()));
        product.setCategory(category);
    }

    private void saveGalleryImages(ProductEntity product, List<ProductImageRequest> galleryImages) {
        if (galleryImages == null || galleryImages.isEmpty()) {
            return;
        }
        List<ProductImageRequest> sorted = galleryImages.stream()
                .sorted(Comparator.comparingInt(image -> image.sortOrder() != null ? image.sortOrder() : 0))
                .toList();
        int order = 0;
        for (ProductImageRequest imageRequest : sorted) {
            ProductImageEntity image = ProductImageEntity.builder()
                    .product(product)
                    .url(imageRequest.url().trim())
                    .sortOrder(imageRequest.sortOrder() != null ? imageRequest.sortOrder() : order++)
                    .primaryImage(Boolean.TRUE.equals(imageRequest.primary()))
                    .build();
            productImageRepository.save(image);
        }
    }

    private void requireUniqueSlug(ProductEntity product) {
        if (!StringUtils.hasText(product.getSlug())) {
            return;
        }
        String tenantId = product.getTenantId();
        boolean taken = product.getId() == null
                ? productRepository.existsByTenantIdAndSlug(tenantId, product.getSlug())
                : productRepository.existsByTenantIdAndSlugAndIdNot(tenantId, product.getSlug(), product.getId());
        if (taken) {
            throw new ConflictException("Product slug is already in use: " + product.getSlug(), "PRODUCT_SLUG_EXISTS");
        }
    }

    private long activeItemCount(ProductEntity product) {
        return itemRepository.countByProductIdAndStatus(product.getId(), ItemStatus.ACTIVE);
    }

    private void requireEditable(ProductEntity product) {
        if (!canEdit(product)) {
            throw new ForbiddenException(
                    "This product was created by another store or organization and cannot be changed here.",
                    "PRODUCT_EDIT_NOT_ALLOWED");
        }
    }

    private boolean canEdit(ProductEntity product) {
        return editPolicy.canEdit(
                product.getTenantId(),
                product.getOriginOrganizationId(),
                product.getOriginStoreId(),
                EcommercePermissions.PRODUCT_ADMIN_UPDATE);
    }

    /** SUPER_ADMIN may target any tenant (explicit or through the category); everyone else writes to their own. */
    private String resolveCreateTenantId(String requestedTenantId, CategoryEntity category) {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasRole(PlatformRoles.SUPER_ADMIN)) {
            String tenantId = StringUtils.hasText(requestedTenantId)
                    ? requestedTenantId.trim()
                    : category != null ? category.getTenantId() : null;
            if (tenantId == null && !StringUtils.hasText(user.tenantId())) {
                throw new BadRequestException(
                        "tenantId is required: select a category or pass tenantId when no tenant is active.", "VALIDATION_FAILED");
            }
            return accessGuard.resolveTenantIdForWrite(tenantId);
        }
        return accessGuard.resolveTenantIdForWrite(null);
    }

    /** SUPER_ADMIN: every tenant unless {@code tenantId} is given; everyone else: their own tenant. */
    private Specification<ProductEntity> tenantScopeSpec(String requestedTenantId) {
        String tenantFilter = accessGuard.resolveTenantFilter(requestedTenantId);
        return (root, query, cb) -> tenantFilter == null ? cb.conjunction() : cb.equal(root.get("tenantId"), tenantFilter);
    }

    private static Specification<ProductEntity> buildAdminFilterSpec(String search, ProductStatus status, String categoryId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(search)) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Subquery<String> matchingItem = query.subquery(String.class);
                Root<ItemEntity> item = matchingItem.from(ItemEntity.class);
                matchingItem.select(item.get("productId")).where(
                        cb.equal(item.get("productId"), root.get("id")),
                        cb.or(
                                cb.like(cb.lower(item.get("sku")), pattern),
                                cb.like(cb.lower(item.get("barcode")), pattern)
                        ));
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("brand")), pattern),
                        cb.exists(matchingItem)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(categoryId)) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId.trim()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Sort resolveSort(String sortField, String sortDirection) {
        String field = switch (sortField != null ? sortField : "updatedDate") {
            case "name" -> "name";
            case "createdDate" -> "createdDate";
            default -> "updatedDate";
        };
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, field);
    }

    private ProductEntity requireProduct(String productId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        accessGuard.requireTenant(product.getTenantId());
        return product;
    }

    private CategoryEntity findCategory(String categoryId) {
        if (!StringUtils.hasText(categoryId)) {
            return null;
        }
        CategoryEntity category = categoryRepository.findById(categoryId.trim())
                .orElseThrow(() -> new BadRequestException("Selected category was not found.", "PRODUCT_CATEGORY_INVALID"));
        accessGuard.requireTenant(category.getTenantId());
        return category;
    }

    private Map<String, Long> itemCountsByProduct(List<ProductEntity> products) {
        if (products.isEmpty()) {
            return Map.of();
        }
        List<String> productIds = products.stream().map(ProductEntity::getId).toList();
        return itemRepository.countByProductIds(productIds).stream()
                .collect(Collectors.toMap(row -> (String) row[0], row -> (Long) row[1]));
    }

    private ProductListItemResponse toListItem(ProductEntity product, long itemCount) {
        CategoryEntity category = product.getCategory();
        return new ProductListItemResponse(
                product.getId(),
                product.getTenantId(),
                product.getName(),
                product.getSlug(),
                product.getBrand(),
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                product.getStatus(),
                product.getPrimaryImageUrl(),
                itemCount,
                product.getOriginStoreId(),
                canEdit(product),
                product.getUpdatedDate()
        );
    }

    private ProductResponse toResponse(ProductEntity product, boolean canEdit) {
        List<ProductImageResponse> gallery = productImageRepository.findByProductIdOrderBySortOrderAsc(product.getId()).stream()
                .map(image -> new ProductImageResponse(image.getId(), image.getUrl(), image.getSortOrder(), image.isPrimaryImage()))
                .toList();
        CategorySummaryResponse category = product.getCategory() == null
                ? null
                : new CategorySummaryResponse(product.getCategory().getId(), product.getCategory().getName(), product.getCategory().getSlug());
        return new ProductResponse(
                product.getId(),
                product.getTenantId(),
                product.getName(),
                product.getSlug(),
                product.getBrand(),
                product.getShortDescription(),
                product.getDescription(),
                category,
                product.getStatus(),
                product.getPrimaryImageUrl(),
                gallery,
                product.getOriginOrganizationId(),
                product.getOriginStoreId(),
                canEdit,
                product.getCreatedBy(),
                product.getCreatedDate(),
                product.getUpdatedBy(),
                product.getUpdatedDate(),
                product.getVersion()
        );
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
