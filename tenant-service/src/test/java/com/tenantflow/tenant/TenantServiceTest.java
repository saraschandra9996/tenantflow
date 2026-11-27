package com.tenantflow.tenant;

import com.tenantflow.common.events.TenantEvent;
import com.tenantflow.tenant.model.Tenant;
import com.tenantflow.tenant.repository.TenantRepository;
import com.tenantflow.tenant.service.TenantService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantServiceTest {

    @Mock
    TenantRepository tenants;
    @Mock
    KafkaTemplate<String, TenantEvent> kafkaTemplate;
    @InjectMocks
    TenantService service;

    @Test
    void createPublishesTenantCreatedEvent() {
        when(tenants.existsBySlug("acme")).thenReturn(false);
        when(tenants.save(any(Tenant.class))).thenAnswer(inv -> {
            Tenant t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        Tenant created = service.createTenant("Acme Corp", "Acme", Tenant.Plan.PRO);

        assertEquals("acme", created.getSlug());
        assertEquals(Tenant.TenantStatus.ACTIVE, created.getStatus());
        verify(kafkaTemplate).send(eq("tenant.created"), eq("acme"), any(TenantEvent.class));
    }

    @Test
    void duplicateSlugIsRejected() {
        when(tenants.existsBySlug("acme")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> service.createTenant("Acme Corp", "acme", Tenant.Plan.FREE));
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any(TenantEvent.class));
    }

    @Test
    void getBySlugIsCaseInsensitive() {
        Tenant tenant = Tenant.builder().slug("acme").name("Acme").plan(Tenant.Plan.PRO).build();
        when(tenants.findBySlug("acme")).thenReturn(Optional.of(tenant));
        assertEquals("Acme", service.getBySlug("ACME").getName());
    }
}
