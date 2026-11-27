package com.tenantflow.workflow.model;

import java.time.Duration;

/** Priority drives the SLA clock: the tighter the priority, the sooner the due time. */
public enum Priority {
    LOW(Duration.ofHours(120)),
    MEDIUM(Duration.ofHours(72)),
    HIGH(Duration.ofHours(24)),
    CRITICAL(Duration.ofHours(4));

    private final Duration sla;

    Priority(Duration sla) {
        this.sla = sla;
    }

    public Duration sla() {
        return sla;
    }
}
