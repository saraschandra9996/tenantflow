package com.tenantflow.common.events;

import java.time.Instant;
import java.util.UUID;

/** Published by workflow-service on every create / transition. Consumed by notification- and usage-service. */
public record WorkflowEvent(
        UUID eventId,
        String eventType,          // workflow.created | workflow.updated
        String tenantId,
        UUID workItemId,
        String status,
        String priority,
        String assignee,
        String idempotencyKey,
        Instant occurredAt
) {
    public static WorkflowEvent of(String eventType, String tenantId, UUID workItemId,
                                   String status, String priority, String assignee, String idempotencyKey) {
        return new WorkflowEvent(UUID.randomUUID(), eventType, tenantId, workItemId,
                status, priority, assignee, idempotencyKey, Instant.now());
    }
}
