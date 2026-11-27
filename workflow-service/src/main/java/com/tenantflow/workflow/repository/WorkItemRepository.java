package com.tenantflow.workflow.repository;

import com.tenantflow.workflow.model.WorkItem;
import com.tenantflow.workflow.model.WorkItemStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Every query is tenant-scoped by method name. There is deliberately no
 * {@code findById} use in the service layer — an unscoped lookup would
 * be a cross-tenant leak.
 */
public interface WorkItemRepository extends JpaRepository<WorkItem, UUID> {

    Optional<WorkItem> findByIdAndTenantId(UUID id, String tenantId);

    Page<WorkItem> findByTenantId(String tenantId, Pageable pageable);

    Page<WorkItem> findByTenantIdAndStatus(String tenantId, WorkItemStatus status, Pageable pageable);

    Page<WorkItem> findByTenantIdAndAssigneeEmail(String tenantId, String assigneeEmail, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);
}
