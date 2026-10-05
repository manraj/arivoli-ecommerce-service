package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.StoreItemService;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.dto.request.BulkSaveStoreItemsRequest;
import com.arivoliacademy.ecommerce.dto.request.SaveStoreItemRequest;
import com.arivoliacademy.ecommerce.dto.response.StoreItemResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Store assortment and pricing (roadmap Slice 4.1). */
@RestController
@RequestMapping("/v1/admin/stores/{storeId}/items")
@RequiredArgsConstructor
public class AdminStoreItemController {

    private final StoreItemService storeItemService;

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
            permissions = {EcommercePermissions.PRICING_ADMIN_VIEW}
    )
    public ApiResponse<PageResponse<StoreItemResponse>> listStoreItems(
            @PathVariable String storeId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Boolean listed,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ApiResponse.success(storeItemService.listStoreItems(storeId, search, categoryId, listed, page, size));
    }

    @PutMapping("/{itemId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRICING_ADMIN_UPDATE}
    )
    public ApiResponse<StoreItemResponse> saveStoreItem(
            @PathVariable String storeId,
            @PathVariable String itemId,
            @Valid @RequestBody SaveStoreItemRequest request
    ) {
        return ApiResponse.success(storeItemService.saveStoreItem(storeId, itemId, request));
    }

    @PutMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRICING_ADMIN_UPDATE}
    )
    public ApiResponse<List<StoreItemResponse>> saveStoreItems(
            @PathVariable String storeId,
            @Valid @RequestBody BulkSaveStoreItemsRequest request
    ) {
        return ApiResponse.success(storeItemService.saveStoreItems(storeId, request));
    }
}
