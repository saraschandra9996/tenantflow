package com.tenantflow.workflow;

import com.tenantflow.workflow.model.WorkItemStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorkItemStateMachineTest {

    @Test
    void happyPathDraftToClosed() {
        assertTrue(WorkItemStatus.DRAFT.canTransitionTo(WorkItemStatus.SUBMITTED));
        assertTrue(WorkItemStatus.SUBMITTED.canTransitionTo(WorkItemStatus.IN_PROGRESS));
        assertTrue(WorkItemStatus.IN_PROGRESS.canTransitionTo(WorkItemStatus.RESOLVED));
        assertTrue(WorkItemStatus.RESOLVED.canTransitionTo(WorkItemStatus.CLOSED));
    }

    @Test
    void illegalTransitionsAreRejected() {
        assertFalse(WorkItemStatus.DRAFT.canTransitionTo(WorkItemStatus.RESOLVED));
        assertFalse(WorkItemStatus.DRAFT.canTransitionTo(WorkItemStatus.CLOSED));
        assertFalse(WorkItemStatus.CLOSED.canTransitionTo(WorkItemStatus.IN_PROGRESS));
        assertFalse(WorkItemStatus.RESOLVED.canTransitionTo(WorkItemStatus.DRAFT));
    }

    @Test
    void resolvedCanReopen() {
        assertTrue(WorkItemStatus.RESOLVED.canTransitionTo(WorkItemStatus.IN_PROGRESS));
    }
}
