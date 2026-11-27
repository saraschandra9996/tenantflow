package com.tenantflow.usage.consumer;

import com.tenantflow.common.events.WorkflowEvent;
import com.tenantflow.usage.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class UsageConsumer {

    private final UsageService usageService;

    @KafkaListener(topics = {"workflow.created", "workflow.updated"}, groupId = "usage-service")
    public void onWorkflowEvent(WorkflowEvent event) {
        log.debug("Metering {} for tenant={}", event.eventType(), event.tenantId());
        usageService.record(event);
    }
}
