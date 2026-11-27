package com.tenantflow.notification.service;

import com.tenantflow.common.events.TenantEvent;
import com.tenantflow.common.events.WorkflowEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders and "sends" notifications. The transport here is structured
 * logging (swap {@link #deliver} for SES / SendGrid / Slack without
 * touching the listeners). Deduplication is on the event's idempotency
 * key: Kafka redelivery after a crash must never send a second email.
 * In production this set is a Redis SET with a TTL, not in-memory.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final Set<String> deliveredKeys = ConcurrentHashMap.newKeySet();

    public void onWorkflowEvent(WorkflowEvent event) {
        if (!deliveredKeys.add("workflow:" + event.idempotencyKey())) {
            log.info("Duplicate workflow event ignored, idempotencyKey={}", event.idempotencyKey());
            return;
        }
        String subject = switch (event.eventType()) {
            case "workflow.created" -> "New work item: " + event.workItemId();
            case "workflow.updated" -> "Work item " + event.status() + ": " + event.workItemId();
            default -> "Work item update: " + event.workItemId();
        };
        deliver(event.tenantId(), event.assignee(), subject,
                "Work item %s is now %s (priority %s).".formatted(event.workItemId(), event.status(), event.priority()));
    }

    public void onTenantEvent(TenantEvent event) {
        if (!deliveredKeys.add("tenant:" + event.eventId())) {
            log.info("Duplicate tenant event ignored, eventId={}", event.eventId());
            return;
        }
        deliver(event.tenantId(), null,
                "Welcome to TenantFlow — tenant " + event.tenantSlug() + " is live",
                "Your " + event.plan() + " workspace has been provisioned.");
    }

    private void deliver(String tenantId, String recipient, String subject, String body) {
        // TODO: replace with SES / SendGrid. Kept as structured log so the
        // service runs end-to-end with no external mail account.
        log.info("NOTIFICATION tenant={} to={} subject='{}' body='{}'", tenantId, recipient, subject, body);
    }
}
