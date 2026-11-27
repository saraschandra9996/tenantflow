package com.tenantflow.usage.service;

import com.tenantflow.common.events.WorkflowEvent;
import com.tenantflow.usage.model.TenantUsage;
import com.tenantflow.usage.repository.TenantUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Meters workflow events per tenant per month — the data behind plan
 * limits and billing (FREE 100 work items/month, PRO 10,000, ENTERPRISE
 * unlimited). Deduplication is by idempotency key: the same event
 * redelivered by Kafka must not increment twice. The seen-keys set is
 * in-memory here; in production use a Redis SET with a TTL.
 */
@Service
@RequiredArgsConstructor
public class UsageService {

    private final TenantUsageRepository repository;
    private final java.util.Set<String> seenKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Transactional
    public void record(WorkflowEvent event) {
        if (!seenKeys.add(event.idempotencyKey())) {
            return; // duplicate delivery — already counted
        }
        String month = YearMonth.from(event.occurredAt().atZone(java.time.ZoneOffset.UTC))
                .format(DateTimeFormatter.ofPattern("yyyy-MM"));
        int updated = repository.increment(event.tenantId(), month, event.eventType());
        if (updated == 0) {
            repository.save(TenantUsage.builder()
                    .tenantId(event.tenantId())
                    .month(month)
                    .eventType(event.eventType())
                    .count(1L)
                    .build());
        }
    }

    @Transactional(readOnly = true)
    public List<TenantUsage> monthlyUsage(String tenantId, String month) {
        String effectiveMonth = (month == null || month.isBlank())
                ? YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
                : month;
        return repository.findByTenantIdAndMonth(tenantId, effectiveMonth);
    }
}
