package com.tenantflow.usage.repository;

import com.tenantflow.usage.model.TenantUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TenantUsageRepository extends JpaRepository<TenantUsage, UUID> {

    List<TenantUsage> findByTenantIdAndMonth(String tenantId, String month);

    /**
     * Atomic increment — one UPDATE, no read-modify-write race between
     * concurrent consumers. Returns 0 when no row exists yet, in which
     * case the service inserts the first row.
     */
    @Modifying
    @Query("UPDATE TenantUsage u SET u.count = u.count + 1 WHERE u.tenantId = :tenantId AND u.month = :month AND u.eventType = :eventType")
    int increment(@Param("tenantId") String tenantId, @Param("month") String month, @Param("eventType") String eventType);
}
