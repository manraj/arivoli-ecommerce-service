package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.exception.MaanAccessDeniedException;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

/**
 * Edit governance for the tenant-shared catalog (roadmap D-4). Everyone in the tenant can read and use
 * catalog records, but changes are limited to the node that created them:
 * TENANT_ADMIN any record in the tenant; store roles (ORG_ADMIN, ECOM_ADMIN, ECOM_MANAGER) records created by
 * their store, which is an organization (D-10).
 */
@Component
public class CatalogEditPolicy {

    public boolean canEdit(String tenantId, String originOrganizationId, String managePermission) {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasRole(PlatformRoles.SUPER_ADMIN)) {
            return true;
        }
        if (!user.hasPermission(managePermission) || !Objects.equals(user.tenantId(), tenantId)) {
            return false;
        }
        if (user.hasRole(PlatformRoles.TENANT_ADMIN)) {
            return true;
        }
        return user.hasAnyRole(PlatformRoles.ORG_ADMIN, PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER)
                && belongsToUserOrganization(user, originOrganizationId);
    }

    /**
     * Store recorded as creator: null for tenant-wide roles. Store roles must have a store in the session so the
     * record knows which store may edit it.
     */
    public String originOrganizationIdForCreate() {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasRole(PlatformRoles.SUPER_ADMIN) || user.hasRole(PlatformRoles.TENANT_ADMIN)) {
            return null;
        }
        if (!StringUtils.hasText(user.organizationId())) {
            throw new MaanAccessDeniedException("Active store context is required");
        }
        return user.organizationId();
    }

    private static boolean belongsToUserOrganization(AuthenticatedUser user, String organizationId) {
        if (!StringUtils.hasText(organizationId)) {
            return false;
        }
        return organizationId.equals(user.organizationId())
                || (user.organizationIds() != null && user.organizationIds().contains(organizationId));
    }
}
