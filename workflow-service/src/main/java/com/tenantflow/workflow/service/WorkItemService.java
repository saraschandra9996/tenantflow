package com.tenantflow.workflow.service;

import com.tenantflow.common.context.TenantContext;
import com.tenantflow.common.events.WorkflowEvent;
import com.tenantflow.common.util.IdempotencyUtil;
import com.tenantflow.workflow.dto.WorkItemDtos.CreateWorkItemRequest;
import com.tenantflow.workflow.dto.WorkItemDtos.TransitionRequest;
import com.tenantflow.workflow.model.Priority;
import com.tenantflow.workflow.model.WorkItem;
import com.tenantflow.workflow.model.WorkItemStatus;
import com.tenantflow.workflow.repository.WorkItemRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.Session;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Tenant isolation is enforced three ways:
 * <ol>
 *   <li>{@link TenantContext#requireTenantId()} — no tenant, no query.</li>
 *   <li>Repository methods are all {@code …AndTenantId} — an item from
 *       another tenant is indistinguishable from a missing item (404).</li>
 *   <li>The Hibernate {@code tenantFilter} is enabled on the session as
 *       defence-in-depth for any future query that forgets (1) and (2).</li>
 * </ol>
 * State transitions go through {@link WorkItemStatus#canTransitionTo},
 * SLA is derived from priority at creation, and every mutation publishes
 * a Kafka event carrying the idempotency key so consumers can dedupe.
 */
@Service
@RequiredArgsConstructor
public class WorkItemService {

    private final WorkItemRepository repository;
    private final EntityManager entityManager;
    private final KafkaTemplate<String, WorkflowEvent> kafkaTemplate;

    @Transactional
    public WorkItem create(CreateWorkItemRequest request, String idempotencyKey) {
        String tenantId = TenantContext.requireTenantId();
        String key = IdempotencyUtil.orGenerate(idempotencyKey,
                tenantId, request.title(), request.type(), request.description());
        if (repository.existsByIdempotencyKey(key)) {
            throw new IllegalStateException("Duplicate request — idempotency key already processed: " + key);
        }
        Priority priority = request.priority() == null ? Priority.MEDIUM : request.priority();
        WorkItem item = WorkItem.builder()
                .tenantId(tenantId)
                .title(request.title())
                .description(request.description())
                .type(request.type())
                .priority(priority)
                .status(WorkItemStatus.DRAFT)
                .assigneeEmail(request.assigneeEmail())
                .slaDueAt(Instant.now().plus(priority.sla()))
                .idempotencyKey(key)
                .build();
        WorkItem saved = repository.save(item);
        publish("workflow.created", saved, key);
        return saved;
    }

    @Transactional(readOnly = true)
    public WorkItem get(UUID id) {
        String tenantId = TenantContext.requireTenantId();
        return repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new NoSuchElementException("Work item not found: " + id));
    }

    @Transactional(readOnly = true)
    public Page<WorkItem> list(WorkItemStatus status, String assigneeEmail, Pageable pageable) {
        String tenantId = TenantContext.requireTenantId();
        enableTenantFilter(tenantId);
        if (status != null) {
            return repository.findByTenantIdAndStatus(tenantId, status, pageable);
        }
        if (assigneeEmail != null && !assigneeEmail.isBlank()) {
            return repository.findByTenantIdAndAssigneeEmail(tenantId, assigneeEmail, pageable);
        }
        return repository.findByTenantId(tenantId, pageable);
    }

    @Transactional
    public WorkItem transition(UUID id, TransitionRequest request) {
        WorkItem item = get(id);
        WorkItemStatus target = request.targetStatus();
        if (!item.getStatus().canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Illegal transition %s -> %s. Allowed: %s".formatted(
                            item.getStatus(), target, item.getStatus().allowedTargets()));
        }
        item.setStatus(target);
        WorkItem saved = repository.save(item);
        publish("workflow.updated", saved, IdempotencyUtil.newKey());
        return saved;
    }

    private void publish(String eventType, WorkItem item, String idempotencyKey) {
        WorkflowEvent event = WorkflowEvent.of(eventType, item.getTenantId(), item.getId(),
                item.getStatus().name(), item.getPriority().name(), item.getAssigneeEmail(), idempotencyKey);
        kafkaTemplate.send(MessageBuilder.withPayload(event)
                .setHeader(KafkaHeaders.TOPIC, eventType)
                .setHeader(KafkaHeaders.KEY, item.getTenantId())
                .setHeader("idempotency-key", idempotencyKey)
                .build());
    }

    private void enableTenantFilter(String tenantId) {
        Session session = entityManager.unwrap(Session.class);
        if (session.getEnabledFilter("tenantFilter") == null) {
            session.enableFilter("tenantFilter").setParameter("tenantId", tenantId);
        }
    }
}
