package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.CategoryService;
import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.enums.CategoryStatus;
import com.arivoliacademy.ecommerce.dto.request.ReorderCategoryItem;
import com.arivoliacademy.ecommerce.dto.request.SaveCategoryRequest;
import com.arivoliacademy.ecommerce.dto.response.CategoryResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.arivoliacademy.maan.web.helper.ApiResponseHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/admin/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;

    @GetMapping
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
            permissions = {EcommercePermissions.CATEGORY_ADMIN_VIEW}
    )
    public ApiResponse<PageResponse<CategoryResponse>> listCategories(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CategoryStatus status,
            @RequestParam(required = false) String parentId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ApiResponse.success(categoryService.listCategories(tenantId, search, status, parentId, sort, page, size));
    }

    @GetMapping("/tree")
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
            permissions = {EcommercePermissions.CATEGORY_ADMIN_VIEW}
    )
    public ApiResponse<List<CategoryResponse>> getCategoryTree(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) CategoryStatus status
    ) {
        return ApiResponse.success(categoryService.getCategoryTree(tenantId, status));
    }

    @GetMapping("/{categoryId}")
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
            permissions = {EcommercePermissions.CATEGORY_ADMIN_VIEW}
    )
    public ApiResponse<CategoryResponse> getCategory(@PathVariable String categoryId) {
        return ApiResponse.success(categoryService.getCategory(categoryId));
    }

    @PostMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(@Valid @RequestBody SaveCategoryRequest request) {
        return ApiResponseHelper.created(categoryService.createCategory(request));
    }

    @PutMapping("/{categoryId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ApiResponse<CategoryResponse> updateCategory(
            @PathVariable String categoryId,
            @Valid @RequestBody SaveCategoryRequest request
    ) {
        return ApiResponse.success(categoryService.updateCategory(categoryId, request));
    }

    @PatchMapping("/{categoryId}/activate")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ApiResponse<CategoryResponse> activateCategory(@PathVariable String categoryId) {
        return ApiResponse.success(categoryService.activateCategory(categoryId));
    }

    @PatchMapping("/{categoryId}/deactivate")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ApiResponse<CategoryResponse> deactivateCategory(@PathVariable String categoryId) {
        return ApiResponse.success(categoryService.deactivateCategory(categoryId));
    }

    @DeleteMapping("/{categoryId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ApiResponse<Void> deleteCategory(@PathVariable String categoryId) {
        categoryService.deleteCategory(categoryId);
        return ApiResponse.success("Category deleted", null);
    }

    @PatchMapping("/reorder")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN,
                    PlatformRoles.ECOM_ADMIN
            },
            permissions = {EcommercePermissions.CATEGORY_ADMIN_MANAGE}
    )
    public ApiResponse<List<CategoryResponse>> reorderCategories(@RequestBody List<ReorderCategoryItem> items) {
        return ApiResponse.success(categoryService.reorderCategories(items));
    }
}
