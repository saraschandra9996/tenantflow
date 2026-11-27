package com.tenantflow.workflow.dto;

import com.tenantflow.workflow.model.Priority;
import com.tenantflow.workflow.model.WorkItem;
import com.tenantflow.workflow.model.WorkItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class WorkItemDtos {

    private WorkItemDtos() {
    }

    public record CreateWorkItemRequest(
            @NotBlank String title,
            String description,
            @NotBlank String type,
            @NotNull Priority priority,
            String assigneeEmail) {
    }

    public record TransitionRequest(@NotNull WorkItemStatus targetStatus) {
    }

    public record WorkItemResponse(
            UUID id,
            String tenantId,
            String title,
            String description,
            String type,
            Priority priority,
            WorkItemStatus status,
            String assigneeEmail,
            Instant slaDueAt,
            Instant createdAt,
            Instant updatedAt) {

        public static WorkItemResponse from(WorkItem item) {
            return new WorkItemResponse(
                    item.getId(), item.getTenantId(), item.getTitle(), item.getDescription(),
                    item.getType(), item.getPriority(), item.getStatus(), item.getAssigneeEmail(),
                    item.getSlaDueAt(), item.getCreatedAt(), item.getUpdatedAt());
        }
    }
}
