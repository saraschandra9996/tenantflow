package com.tenantflow.usage;

import com.tenantflow.common.events.WorkflowEvent;
import com.tenantflow.usage.model.TenantUsage;
import com.tenantflow.usage.repository.TenantUsageRepository;
import com.tenantflow.usage.service.UsageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsageServiceTest {

    @Mock
    TenantUsageRepository repository;
    @InjectMocks
    UsageService service;

    private WorkflowEvent event(String key) {
        return WorkflowEvent.of("workflow.created", "acme", UUID.randomUUID(),
                "DRAFT", "HIGH", null, key);
    }

    @Test
    void duplicateDeliveryIsCountedOnce() {
        when(repository.increment(anyString(), anyString(), eq("workflow.created"))).thenReturn(1);

        service.record(event("key-1"));
        service.record(event("key-1")); // Kafka redelivery

        verify(repository, times(1)).increment(anyString(), anyString(), eq("workflow.created"));
        verify(repository, never()).save(any(TenantUsage.class));
    }

    @Test
    void firstEventForMonthInsertsRow() {
        when(repository.increment(anyString(), anyString(), eq("workflow.created"))).thenReturn(0);

        service.record(event("key-2"));

        verify(repository, times(1)).save(any(TenantUsage.class));
    }
}
