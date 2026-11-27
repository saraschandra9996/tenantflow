package com.tenantflow.tenant.service;

import com.tenantflow.common.events.TenantEvent;
import com.tenantflow.tenant.model.Tenant;
import com.tenantflow.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Tenant provisioning. The slug is cached in Redis (1h) because every
 * request's tenant lookup hits this path; the DB remains the source of
 * truth and the cache is evicted on any change. Provisioning publishes
 * {@code tenant.created} so notification-service can send the welcome
 * message and usage-service can initialise metering — the HTTP call
 * returns as soon as the tenant row commits, it does not wait for them.
 */
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenants;
    private final KafkaTemplate<String, TenantEvent> kafkaTemplate;

    @Transactional
    @CacheEvict(value = "tenants", key = "#result.slug")
    public Tenant createTenant(String name, String slug, Tenant.Plan plan) {
        String normalised = slug.toLowerCase().trim();
        if (tenants.existsBySlug(normalised)) {
            throw new IllegalArgumentException("Tenant slug already exists: " + normalised);
        }
        Tenant tenant = Tenant.builder()
                .name(name)
                .slug(normalised)
                .plan(plan == null ? Tenant.Plan.FREE : plan)
                .status(Tenant.TenantStatus.ACTIVE)
                .build();
        Tenant saved = tenants.save(tenant);
        kafkaTemplate.send("tenant.created", saved.getSlug(), TenantEvent.created(saved.getSlug(), saved.getSlug(), saved.getPlan().name()));
        return saved;
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "tenants", key = "#slug")
    public Tenant getBySlug(String slug) {
        return tenants.findBySlug(slug.toLowerCase().trim())
                .orElseThrow(() -> new NoSuchElementException("Tenant not found: " + slug));
    }

    @Transactional(readOnly = true)
    public Tenant getById(UUID id) {
        return tenants.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Tenant not found: " + id));
    }
}
