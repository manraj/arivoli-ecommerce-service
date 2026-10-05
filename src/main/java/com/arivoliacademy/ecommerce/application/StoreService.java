package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.domain.entity.EcommerceStoreEntity;
import com.arivoliacademy.ecommerce.domain.enums.StoreStatus;
import com.arivoliacademy.ecommerce.domain.repository.EcommerceStoreRepository;
import com.arivoliacademy.ecommerce.dto.request.EnableStoreRequest;
import com.arivoliacademy.ecommerce.dto.request.UpdateStoreRequest;
import com.arivoliacademy.ecommerce.dto.response.StoreResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class StoreService {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final int MAX_PAGE_SIZE = 200;

    private final EcommerceStoreRepository storeRepository;
    private final AccessGuard accessGuard;

    @Transactional
    public StoreResponse enableStore(EnableStoreRequest request) {
        accessGuard.requireTenant(request.tenantId());
        accessGuard.requireOrganization(request.organizationId());
        if (storeRepository.existsById(request.storeId())) {
            throw new ConflictException("Online store is already enabled for this store.", "STORE_ALREADY_ENABLED");
        }
        String slug = resolveSlug(request.slug(), request.displayName());
        if (storeRepository.existsBySlug(slug)) {
            throw new ConflictException("Store slug is already in use: " + slug, "STORE_SLUG_EXISTS");
        }
        EcommerceStoreEntity store = EcommerceStoreEntity.builder()
                .storeId(request.storeId())
                .tenantId(request.tenantId())
                .organizationId(request.organizationId())
                .slug(slug)
                .displayName(request.displayName().trim())
                .phone(blankToNull(request.phone()))
                .email(blankToNull(request.email()))
                .status(StoreStatus.CLOSED)
                .minOrderAmount(orZero(request.minOrderAmount()))
                .deliveryFee(orZero(request.deliveryFee()))
                .codEnabled(request.codEnabled() == null || request.codEnabled())
                .build();
        return toResponse(storeRepository.save(store));
    }

    @Transactional(readOnly = true)
    public PageResponse<StoreResponse> listStores(StoreStatus status, String search, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("displayName"));
        Page<EcommerceStoreEntity> result = storeRepository.findAll(scopeSpec().and(filterSpec(status, search)), pageable);
        List<StoreResponse> content = result.getContent().stream().map(this::toResponse).toList();
        return PageResponse.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public StoreResponse getStore(String storeId) {
        return toResponse(requireStore(storeId));
    }

    @Transactional(readOnly = true)
    public StoreResponse getCurrentStore() {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (!StringUtils.hasText(user.organizationUnitId())) {
            throw new BadRequestException(
                    "No store in the session. Select a store and use /admin/stores/{storeId}.", "STORE_CONTEXT_MISSING");
        }
        return toResponse(requireStore(user.organizationUnitId()));
    }

    @Transactional
    public StoreResponse updateStore(String storeId, UpdateStoreRequest request) {
        EcommerceStoreEntity store = requireStore(storeId);
        if (!Objects.equals(store.getVersion(), request.version())) {
            throw new ConflictException("Store was updated by someone else. Reload and try again.", "OPTIMISTIC_LOCK");
        }
        String slug = resolveSlug(request.slug(), request.displayName());
        if (storeRepository.existsBySlugAndStoreIdNot(slug, storeId)) {
            throw new ConflictException("Store slug is already in use: " + slug, "STORE_SLUG_EXISTS");
        }
        store.setSlug(slug);
        store.setDisplayName(request.displayName().trim());
        store.setPhone(blankToNull(request.phone()));
        store.setEmail(blankToNull(request.email()));
        store.setMinOrderAmount(request.minOrderAmount());
        store.setDeliveryFee(request.deliveryFee());
        store.setCodEnabled(request.codEnabled());
        return toResponse(storeRepository.save(store));
    }

    @Transactional
    public StoreResponse changeStatus(String storeId, StoreStatus status) {
        EcommerceStoreEntity store = requireStore(storeId);
        store.setStatus(status);
        return toResponse(storeRepository.save(store));
    }

    /** Loads the store and applies the store-data scope of roadmap §5.3 (tenant, organization, own store). */
    EcommerceStoreEntity requireStore(String storeId) {
        EcommerceStoreEntity store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Online store is not enabled for store: " + storeId));
        accessGuard.requireTenant(store.getTenantId());
        accessGuard.requireOrganization(store.getOrganizationId());
        accessGuard.requireOrganizationUnit(store.getStoreId());
        return store;
    }

    /**
     * SUPER_ADMIN: all stores; TENANT_ADMIN: tenant; ORG_ADMIN / ORG_MANAGER: their organizations;
     * store-scoped roles: their own store(s).
     */
    private Specification<EcommerceStoreEntity> scopeSpec() {
        String tenantFilter = accessGuard.resolveTenantFilter(null);
        Set<String> organizationFilter = accessGuard.resolveOrganizationFilter();
        Set<String> storeFilter = accessGuard.resolveOrganizationUnitFilter();
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (tenantFilter != null) {
                predicates.add(cb.equal(root.get("tenantId"), tenantFilter));
            }
            if (organizationFilter != null) {
                predicates.add(root.get("organizationId").in(organizationFilter));
            }
            if (storeFilter != null) {
                predicates.add(root.get("storeId").in(storeFilter));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Specification<EcommerceStoreEntity> filterSpec(StoreStatus status, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(search)) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("displayName")), pattern),
                        cb.like(cb.lower(root.get("slug")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String resolveSlug(String requestedSlug, String displayName) {
        String slug = StringUtils.hasText(requestedSlug) ? requestedSlug.trim().toLowerCase(Locale.ROOT) : SlugUtils.slugify(displayName);
        if (!SLUG_PATTERN.matcher(slug).matches() || slug.length() > 80) {
            throw new BadRequestException(
                    "Store slug must use lowercase letters, numbers and single hyphens (max 80 chars).", "STORE_SLUG_INVALID");
        }
        return slug;
    }

    private StoreResponse toResponse(EcommerceStoreEntity store) {
        return new StoreResponse(
                store.getStoreId(),
                store.getTenantId(),
                store.getOrganizationId(),
                store.getSlug(),
                store.getDisplayName(),
                store.getPhone(),
                store.getEmail(),
                store.getStatus(),
                store.getMinOrderAmount(),
                store.getDeliveryFee(),
                store.isCodEnabled(),
                store.getCreatedBy(),
                store.getCreatedDate(),
                store.getUpdatedBy(),
                store.getUpdatedDate(),
                store.getVersion()
        );
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
