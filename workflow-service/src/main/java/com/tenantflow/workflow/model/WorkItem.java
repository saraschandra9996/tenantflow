package com.tenantflow.workflow.model;

import com.tenantflow.common.web.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import java.time.Instant;
import java.util.UUID;

/**
 * Core entity. Multi-tenancy is shared-DB / shared-schema: every row
 * carries {@code tenant_id}, and the Hibernate {@code tenantFilter}
 * (enabled per session in the service layer) adds
 * {@code tenant_id = :tenantId} to every query — a defence-in-depth
 * layer under the explicit {@code findByTenantId…} repository methods.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "work_items")
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = String.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class WorkItem extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** INCIDENT | REQUEST | TASK | CHANGE — mirrors ServiceNow / Salesforce case types. */
    @Column(nullable = false)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkItemStatus status;

    @Column(name = "assignee_email")
    private String assigneeEmail;

    @Column(name = "sla_due_at")
    private Instant slaDueAt;

    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;
}
