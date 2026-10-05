package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.ProductService;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.dto.request.SaveProductRequest;
import com.arivoliacademy.ecommerce.dto.response.ProductPageResponse;
import com.arivoliacademy.ecommerce.dto.response.ProductResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

    @GetMapping("/products")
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
    public ApiResponse<ProductPageResponse> listProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String tenantId
    ) {
        return ApiResponse.success(productService.listAdminProducts(
                tenantId, page, size, sort, direction, search, status, categoryId));
    }

    @PostMapping("/products")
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
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(@Valid @RequestBody SaveProductRequest request) {
        return ApiResponseHelper.created(productService.createProduct(request));
    }

    @GetMapping("/products/{productId}")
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
    public ApiResponse<ProductResponse> getProduct(@PathVariable String productId) {
        return ApiResponse.success(productService.getAdminProduct(productId));
    }

    @PutMapping("/products/{productId}")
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
    public ApiResponse<ProductResponse> updateProduct(
            @PathVariable String productId,
            @Valid @RequestBody SaveProductRequest request
    ) {
        return ApiResponse.success(productService.updateProduct(productId, request));
    }

    @PatchMapping("/products/{productId}/activate")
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
    public ApiResponse<ProductResponse> activateProduct(@PathVariable String productId) {
        return ApiResponse.success(productService.activateProduct(productId));
    }

    @PatchMapping("/products/{productId}/deactivate")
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
    public ApiResponse<ProductResponse> deactivateProduct(@PathVariable String productId) {
        return ApiResponse.success(productService.deactivateProduct(productId));
    }
}
