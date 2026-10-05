package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.StoreService;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.enums.StoreStatus;
import com.arivoliacademy.ecommerce.dto.request.EnableStoreRequest;
import com.arivoliacademy.ecommerce.dto.request.UpdateStoreRequest;
import com.arivoliacademy.ecommerce.dto.response.StoreResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.arivoliacademy.maan.web.helper.ApiResponseHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/stores")
@RequiredArgsConstructor
public class AdminStoreController {

    private final StoreService storeService;

    @PostMapping
    @RequireAccess(
            roles = {PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN},
            permissions = {EcommercePermissions.STORE_ADMIN_MANAGE}
    )
    public ResponseEntity<ApiResponse<StoreResponse>> enableStore(@Valid @RequestBody EnableStoreRequest request) {
        return ApiResponseHelper.created(storeService.enableStore(request));
    }

    @GetMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_MANAGER,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER,
                    PlatformRoles.STAFF
            },
            permissions = {EcommercePermissions.STORE_ADMIN_VIEW}
    )
    public ApiResponse<PageResponse<StoreResponse>> listStores(
            @RequestParam(required = false) StoreStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.success(storeService.listStores(status, search, page, size));
    }

    @GetMapping("/current")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_MANAGER,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER,
                    PlatformRoles.STAFF
            },
            permissions = {EcommercePermissions.STORE_ADMIN_VIEW}
    )
    public ApiResponse<StoreResponse> getCurrentStore() {
        return ApiResponse.success(storeService.getCurrentStore());
    }

    @GetMapping("/{storeId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_MANAGER,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER,
                    PlatformRoles.STAFF
            },
            permissions = {EcommercePermissions.STORE_ADMIN_VIEW}
    )
    public ApiResponse<StoreResponse> getStore(@PathVariable String storeId) {
        return ApiResponse.success(storeService.getStore(storeId));
    }

    @PutMapping("/{storeId}")
    @RequireAccess(
            roles = {PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_UNIT_ADMIN},
            permissions = {EcommercePermissions.STORE_ADMIN_MANAGE}
    )
    public ApiResponse<StoreResponse> updateStore(
            @PathVariable String storeId,
            @Valid @RequestBody UpdateStoreRequest request
    ) {
        return ApiResponse.success(storeService.updateStore(storeId, request));
    }

    @PatchMapping("/{storeId}/open")
    @RequireAccess(
            roles = {PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_UNIT_ADMIN},
            permissions = {EcommercePermissions.STORE_ADMIN_MANAGE}
    )
    public ApiResponse<StoreResponse> openStore(@PathVariable String storeId) {
        return ApiResponse.success(storeService.changeStatus(storeId, StoreStatus.OPEN));
    }

    @PatchMapping("/{storeId}/close")
    @RequireAccess(
            roles = {PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_UNIT_ADMIN},
            permissions = {EcommercePermissions.STORE_ADMIN_MANAGE}
    )
    public ApiResponse<StoreResponse> closeStore(@PathVariable String storeId) {
        return ApiResponse.success(storeService.changeStatus(storeId, StoreStatus.CLOSED));
    }
}
