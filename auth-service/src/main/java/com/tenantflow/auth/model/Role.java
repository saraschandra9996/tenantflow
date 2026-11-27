package com.tenantflow.auth.model;

/** Tenant-scoped roles. TENANT_ADMIN can manage users in their own tenant only. */
public enum Role {
    TENANT_ADMIN,
    MANAGER,
    USER
}
