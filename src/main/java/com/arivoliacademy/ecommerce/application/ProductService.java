package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductImageEntity;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.StockStatus;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductImageRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.request.ProductImageRequest;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.ecommerce.dto.response.CategoryResponse;
import com.arivoliacademy.ecommerce.dto.response.CategorySummaryResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductImageResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductListItemResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductPageResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductImageRepository productImageRepository;

    @Transactional(readOnly = true)
    public ProductPageResponse listAdminProducts(
            int page,
            int size,
            String sortField,
            String sortDirection,
            String search,
            ProductStatus status,
            String categoryId
    ) {
        Pageable pageable = PageRequest.of(page, size, resolveSort(sortField, sortDirection));
        Specification<ProductEntity> spec = buildAdminSpec(search, status, categoryId);
        Page<ProductEntity> result = productRepository.findAll(spec, pageable);
        List<ProductListItemResponse> items = result.getContent().stream().map(this::toListItem).toList();
        return new ProductPageResponse(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ProductResponse getAdminProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse createProduct(SaveProductRequest request) {
        ProductEntity product = new ProductEntity();
        applyRequest(product, request, true);
        if (Boolean.TRUE.equals(request.activate())) {
            ProductPublishValidator.validateForActive(product);
            product.setStatus(ProductStatus.ACTIVE);
        } else {
            product.setStatus(ProductStatus.DRAFT);
        }
        validateUniqueFields(product);
        ProductEntity saved = productRepository.save(product);
        saveGalleryImages(saved, request.galleryImages());
        return toResponse(requireProduct(saved.getId()));
    }

    @Transactional
    public ProductResponse updateProduct(String productId, SaveProductRequest request) {
        ProductEntity product = requireProduct(productId);
        if (product.getStatus() == ProductStatus.ACTIVE && !Boolean.TRUE.equals(request.activate())) {
            ProductPublishValidator.validateActiveUpdate(product, request);
        }
        applyRequest(product, request, false);
        if (Boolean.TRUE.equals(request.activate())) {
            ProductPublishValidator.validateForActive(product);
            product.setStatus(ProductStatus.ACTIVE);
        } else if (Boolean.FALSE.equals(request.activate())) {
            product.setStatus(ProductStatus.INACTIVE);
        }
        validateUniqueFields(product);
        ProductEntity saved = productRepository.save(product);
        productImageRepository.deleteByProductId(saved.getId());
        saveGalleryImages(saved, request.galleryImages());
        return toResponse(requireProduct(saved.getId()));
    }

    @Transactional
    public ProductResponse activateProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        ProductPublishValidator.validateForActive(product);
        product.setStatus(ProductStatus.ACTIVE);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse deactivateProduct(String productId) {
        ProductEntity product = requireProduct(productId);
        product.setStatus(ProductStatus.INACTIVE);
        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listStorefrontProducts() {
        Specification<ProductEntity> spec = (root, query, cb) -> cb.equal(root.get("status"), ProductStatus.ACTIVE);
        return productRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "updatedDate")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getStorefrontProduct(String productId) {
        ProductEntity product = productRepository.findByIdAndStatus(productId, ProductStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(category -> new CategoryResponse(category.getId(), category.getName(), category.getSlug(), category.getParentId()))
                .toList();
    }

    private void applyRequest(ProductEntity product, SaveProductRequest request, boolean isCreate) {
        product.setName(request.name().trim());
        String slug = request.slug() != null && !request.slug().isBlank()
                ? SlugUtils.slugify(request.slug())
                : SlugUtils.slugify(request.name());
        product.setSlug(slug.isBlank() ? null : slug);
        product.setSku(blankToNull(request.sku()));
        product.setShortDescription(blankToNull(request.shortDescription()));
        product.setDescription(blankToNull(request.description()));
        product.setRegularPrice(request.regularPrice());
        product.setSalePrice(request.salePrice());
        product.setTrackInventory(Boolean.TRUE.equals(request.trackInventory()));
        product.setStockQuantity(request.stockQuantity() != null ? Math.max(0, request.stockQuantity()) : 0);
        product.setStockStatus(resolveStockStatus(product.isTrackInventory(), product.getStockQuantity()));
        product.setPrimaryImageUrl(blankToNull(request.primaryImageUrl()));

        if (request.categoryId() != null && !request.categoryId().isBlank()) {
            CategoryEntity category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new BadRequestException("Selected category was not found."));
            product.setCategory(category);
        } else if (isCreate) {
            product.setCategory(null);
        }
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

    private void validateUniqueFields(ProductEntity product) {
        if (product.getSlug() != null && !product.getSlug().isBlank()) {
            boolean slugConflict = product.getId() == null
                    ? productRepository.existsBySlug(product.getSlug())
                    : productRepository.existsBySlugAndIdNot(product.getSlug(), product.getId());
            if (slugConflict) {
                throw new ConflictException("Slug is already in use.");
            }
        }
        if (product.getSku() != null && !product.getSku().isBlank()) {
            boolean skuConflict = product.getId() == null
                    ? productRepository.existsBySku(product.getSku())
                    : productRepository.existsBySkuAndIdNot(product.getSku(), product.getId());
            if (skuConflict) {
                throw new ConflictException("SKU is already in use.");
            }
        }
    }

    private Specification<ProductEntity> buildAdminSpec(String search, ProductStatus status, String categoryId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("sku")), pattern)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (categoryId != null && !categoryId.isBlank()) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Sort resolveSort(String sortField, String sortDirection) {
        String field = switch (sortField != null ? sortField : "updatedDate") {
            case "name" -> "name";
            case "createdDate" -> "createdDate";
            case "price" -> "regularPrice";
            default -> "updatedDate";
        };
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, field);
    }

    private StockStatus resolveStockStatus(boolean trackInventory, int stockQuantity) {
        if (!trackInventory) {
            return StockStatus.IN_STOCK;
        }
        return stockQuantity > 0 ? StockStatus.IN_STOCK : StockStatus.OUT_OF_STOCK;
    }

    private ProductEntity requireProduct(String productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    private ProductListItemResponse toListItem(ProductEntity product) {
        return new ProductListItemResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getSku(),
                product.getCategory() != null ? product.getCategory().getName() : null,
                product.getRegularPrice(),
                product.getSalePrice(),
                product.getStatus(),
                product.getStockStatus(),
                product.getStockQuantity(),
                product.isTrackInventory(),
                product.getPrimaryImageUrl(),
                product.getUpdatedDate()
        );
    }

    private ProductResponse toResponse(ProductEntity product) {
        List<ProductImageResponse> gallery = productImageRepository.findByProductIdOrderBySortOrderAsc(product.getId()).stream()
                .map(image -> new ProductImageResponse(image.getId(), image.getUrl(), image.getSortOrder(), image.isPrimaryImage()))
                .toList();
        CategorySummaryResponse category = product.getCategory() == null
                ? null
                : new CategorySummaryResponse(product.getCategory().getId(), product.getCategory().getName(), product.getCategory().getSlug());
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getSku(),
                product.getShortDescription(),
                product.getDescription(),
                category,
                product.getRegularPrice(),
                product.getSalePrice(),
                product.getStatus(),
                product.isTrackInventory(),
                product.getStockQuantity(),
                product.getStockStatus(),
                product.getPrimaryImageUrl(),
                gallery,
                product.getCreatedBy(),
                product.getCreatedDate(),
                product.getUpdatedBy(),
                product.getUpdatedDate()
        );
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
