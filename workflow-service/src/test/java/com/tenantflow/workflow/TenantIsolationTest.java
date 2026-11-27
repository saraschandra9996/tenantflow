package com.tenantflow.workflow;

import com.tenantflow.common.context.TenantContext;
import com.tenantflow.workflow.model.WorkItem;
import com.tenantflow.workflow.repository.WorkItemRepository;
import com.tenantflow.workflow.service.WorkItemService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Proves the core tenancy guarantee: a caller in tenant "acme" can never
 * read an item that belongs to tenant "globex", even with its UUID.
 * The service only ever queries by (id, tenantId), so the other tenant's
 * row is indistinguishable from a missing row — 404, not 403, so the
 * caller cannot even probe for its existence.
 */
@ExtendWith(MockitoExtension.class)
class TenantIsolationTest {

    @Mock
    WorkItemRepository repository;
    @Mock
    EntityManager entityManager;
    @Mock
    KafkaTemplate<String, com.tenantflow.common.events.WorkflowEvent> kafkaTemplate;
    @InjectMocks
    WorkItemService service;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void crossTenantReadReturns404() {
        UUID itemId = UUID.randomUUID();
        TenantContext.setTenantId("acme");
        when(repository.findByIdAndTenantId(itemId, "acme")).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> service.get(itemId));
        verify(repository).findByIdAndTenantId(itemId, "acme");
        verify(repository, never()).findById(itemId);
    }

    @Test
    void sameTenantReadSucceeds() {
        UUID itemId = UUID.randomUUID();
        TenantContext.setTenantId("acme");
        WorkItem item = WorkItem.builder().id(itemId).tenantId("acme").title("VPN access").build();
        when(repository.findByIdAndTenantId(itemId, "acme")).thenReturn(Optional.of(item));

        assertEquals("VPN access", service.get(itemId).getTitle());
    }

    @Test
    void noTenantInContextFailsFast() {
        assertThrows(IllegalStateException.class, () -> service.get(UUID.randomUUID()));
    }
}
