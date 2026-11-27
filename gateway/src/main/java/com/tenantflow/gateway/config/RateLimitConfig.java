package com.tenantflow.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

/**
 * Rate-limit key = tenant (from the propagated X-Tenant-ID header),
 * falling back to the client IP for unauthenticated routes. Per-tenant
 * limiting is what stops one noisy tenant from starving the others —
 * the same isolation idea as the data layer, applied to throughput.
 */
@Configuration
public class RateLimitConfig {

    @Bean
    public KeyResolver tenantKeyResolver() {
        return exchange -> Mono.justOrEmpty(
                exchange.getRequest().getHeaders().getFirst("X-Tenant-ID"))
                .defaultIfEmpty(exchange.getRequest().getRemoteAddress() != null
                        ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                        : "unknown");
    }
}
