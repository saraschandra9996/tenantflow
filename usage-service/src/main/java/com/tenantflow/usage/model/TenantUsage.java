package com.tenantflow.usage.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One row per (tenant, month, event type). Increment is a single UPDATE … SET count = count + 1, so concurrent consumers cannot lose counts. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "tenant_usage", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "month", "event_type"}))
public class TenantUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    /** yyyy-MM, e.g. "2026-11". */
    @Column(nullable = false)
    private String month;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private long count;
}
