package com.tenantflow.common.events;

import java.time.Instant;
import java.util.UUID;

/** Published by tenant-service when a tenant is provisioned. */
public record TenantEvent(
        UUID eventId,
        String eventType,          // tenant.created
        String tenantId,
        String tenantSlug,
        String plan,
        Instant occurredAt
) {
    public static TenantEvent created(String tenantId, String tenantSlug, String plan) {
        return new TenantEvent(UUID.randomUUID(), "tenant.created", tenantId, tenantSlug, plan, Instant.now());
    }
}
