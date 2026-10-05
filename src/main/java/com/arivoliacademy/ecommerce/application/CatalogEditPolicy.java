package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

/**
 * Edit governance for the tenant-shared catalog (roadmap D-4). Everyone in the tenant can read and use
 * catalog records, but changes are limited to the node that created them:
 * TENANT_ADMIN any record in the tenant, ORG_ADMIN records created by its organizations,
 * store roles records created by their store.
 */
@Component
public class CatalogEditPolicy {

    public boolean canEdit(String tenantId, String originOrganizationId, String originStoreId, String managePermission) {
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
        if (user.hasRole(PlatformRoles.ORG_ADMIN) && belongsToUserOrganization(user, originOrganizationId)) {
            return true;
        }
        return user.hasAnyRole(PlatformRoles.ORG_UNIT_ADMIN, PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER)
                && belongsToUserStore(user, originStoreId);
    }

    /** Organization recorded as creator: null for tenant-wide roles. */
    public String originOrganizationIdForCreate() {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasRole(PlatformRoles.SUPER_ADMIN) || user.hasRole(PlatformRoles.TENANT_ADMIN)) {
            return null;
        }
        return StringUtils.hasText(user.organizationId()) ? user.organizationId() : null;
    }

    /** Store recorded as creator: null for organization-level roles, which edit by organization instead. */
    public String originStoreIdForCreate() {
        AuthenticatedUser user = CurrentUserContext.getRequiredUser();
        if (user.hasAnyRole(PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_MANAGER)) {
            return null;
        }
        return StringUtils.hasText(user.organizationUnitId()) ? user.organizationUnitId() : null;
    }

    private static boolean belongsToUserOrganization(AuthenticatedUser user, String organizationId) {
        if (!StringUtils.hasText(organizationId)) {
            return false;
        }
        return organizationId.equals(user.organizationId())
                || (user.organizationIds() != null && user.organizationIds().contains(organizationId));
    }

    private static boolean belongsToUserStore(AuthenticatedUser user, String storeId) {
        if (!StringUtils.hasText(storeId)) {
            return false;
        }
        return storeId.equals(user.organizationUnitId())
                || (user.organizationUnitIds() != null && user.organizationUnitIds().contains(storeId));
    }
}
