package com.tenantflow.notification.consumer;

import com.tenantflow.common.events.TenantEvent;
import com.tenantflow.common.events.WorkflowEvent;
import com.tenantflow.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Consumes workflow.* and tenant.created. {@code @RetryableTopic} retries
 * with backoff (1s, 2s, 4s) and then routes the record to a dead-letter
 * topic ({@code <topic>-dlt}) instead of blocking the partition forever —
 * a poison message must never halt notifications for every tenant.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsumer {

    private final NotificationService notificationService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = "-dlt")
    @KafkaListener(topics = {"workflow.created", "workflow.updated"}, groupId = "notification-service",
            containerFactory = "workflowListenerFactory")
    public void onWorkflowEvent(WorkflowEvent event,
                                @Header(value = "idempotency-key", required = false) String idempotencyKey) {
        log.info("Received {} for tenant={} workItem={}", event.eventType(), event.tenantId(), event.workItemId());
        notificationService.onWorkflowEvent(event);
    }

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = "-dlt")
    @KafkaListener(topics = "tenant.created", groupId = "notification-service",
            containerFactory = "tenantListenerFactory")
    public void onTenantEvent(TenantEvent event) {
        log.info("Received tenant.created for tenant={}", event.tenantSlug());
        notificationService.onTenantEvent(event);
    }

    @DltHandler
    public void handleDeadLetter(Object record) {
        log.error("Notification record exhausted retries and went to DLQ: {}", record);
    }
}
