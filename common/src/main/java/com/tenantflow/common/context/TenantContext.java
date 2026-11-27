package com.tenantflow.common.context;

/**
 * Holds the current tenant for the duration of one request / message.
 *
 * <p>Populated by {@link TenantContextFilter} from the {@code X-Tenant-ID}
 * header (set by the gateway after JWT validation) or from the JWT
 * {@code tenant_id} claim. Every data-access path in workflow-service and
 * tenant-service reads this value and scopes queries to it — no service
 * method may query without a tenant. The value is always cleared in a
 * {@code finally} block so a pooled thread never leaks one tenant's
 * identity into the next request.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }

    /** Fail fast rather than silently returning another tenant's data. */
    public static String requireTenantId() {
        String tenantId = CURRENT_TENANT.get();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("No tenant in context — X-Tenant-ID header is required");
        }
        return tenantId;
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }
}
