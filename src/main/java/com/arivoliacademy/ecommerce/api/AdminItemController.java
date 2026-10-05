package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.ItemService;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.dto.request.SaveItemRequest;
import com.arivoliacademy.ecommerce.dto.response.ItemResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Items (SKUs) are covered by the product permissions; there are no separate item permissions. */
@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminItemController {

    private final ItemService itemService;

    @GetMapping("/products/{productId}/items")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ORG_MANAGER,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER,
                    PlatformRoles.STAFF
            },
            permissions = {EcommercePermissions.PRODUCT_ADMIN_VIEW}
    )
    public ApiResponse<List<ItemResponse>> listItems(@PathVariable String productId) {
        return ApiResponse.success(itemService.listProductItems(productId));
    }

    @PostMapping("/products/{productId}/items")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRODUCT_ADMIN_CREATE}
    )
    public ResponseEntity<ApiResponse<ItemResponse>> createItem(
            @PathVariable String productId,
            @Valid @RequestBody SaveItemRequest request
    ) {
        return ApiResponseHelper.created(itemService.createItem(productId, request));
    }

    @PutMapping("/items/{itemId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRODUCT_ADMIN_UPDATE}
    )
    public ApiResponse<ItemResponse> updateItem(@PathVariable String itemId, @Valid @RequestBody SaveItemRequest request) {
        return ApiResponse.success(itemService.updateItem(itemId, request));
    }

    @PatchMapping("/items/{itemId}/activate")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRODUCT_ADMIN_UPDATE}
    )
    public ApiResponse<ItemResponse> activateItem(@PathVariable String itemId) {
        return ApiResponse.success(itemService.activateItem(itemId));
    }

    @PatchMapping("/items/{itemId}/deactivate")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN,
                    PlatformRoles.ECOM_MANAGER
            },
            permissions = {EcommercePermissions.PRODUCT_ADMIN_UPDATE}
    )
    public ApiResponse<ItemResponse> deactivateItem(@PathVariable String itemId) {
        return ApiResponse.success(itemService.deactivateItem(itemId));
    }
}
