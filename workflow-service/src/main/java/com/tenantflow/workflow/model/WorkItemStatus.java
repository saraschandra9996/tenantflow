package com.tenantflow.workflow.model;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * State machine for a WorkItem (ServiceNow ticket / Workday request /
 * Salesforce case). Every transition is validated in
 * {@link com.tenantflow.workflow.service.WorkItemService} — an illegal
 * transition is a 409, never a silent no-op.
 */
public enum WorkItemStatus {
    DRAFT,
    SUBMITTED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED,
    CANCELLED;

    private static final Map<WorkItemStatus, Set<WorkItemStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(SUBMITTED, CANCELLED),
            SUBMITTED, Set.of(IN_PROGRESS, CANCELLED),
            IN_PROGRESS, Set.of(RESOLVED, CANCELLED),
            RESOLVED, Set.of(CLOSED, IN_PROGRESS),
            CLOSED, Set.of(),
            CANCELLED, Set.of());

    public boolean canTransitionTo(WorkItemStatus target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    public Set<WorkItemStatus> allowedTargets() {
        return EnumSet.copyOf(ALLOWED.getOrDefault(this, Set.of()));
    }
}
