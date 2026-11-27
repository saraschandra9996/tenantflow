package com.tenantflow.common;

import com.tenantflow.common.context.TenantContext;
import com.tenantflow.common.util.IdempotencyUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TenantContextTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void setAndRequireReturnsTenant() {
        TenantContext.setTenantId("acme");
        assertEquals("acme", TenantContext.requireTenantId());
    }

    @Test
    void requireWithoutTenantThrows() {
        assertThrows(IllegalStateException.class, TenantContext::requireTenantId);
    }

    @Test
    void clearRemovesTenantSoPooledThreadsDoNotLeak() {
        TenantContext.setTenantId("acme");
        TenantContext.clear();
        assertNull(TenantContext.getTenantId());
    }

    @Test
    void idempotencyHashIsDeterministicAndKeyIsPreserved() {
        assertEquals(IdempotencyUtil.hash("a", "b"), IdempotencyUtil.hash("a", "b"));
        assertNotEquals(IdempotencyUtil.hash("a", "b"), IdempotencyUtil.hash("a", "c"));
        assertEquals("client-key", IdempotencyUtil.orGenerate("client-key", "a"));
        assertNotNull(IdempotencyUtil.orGenerate(null, "a"));
    }
}
