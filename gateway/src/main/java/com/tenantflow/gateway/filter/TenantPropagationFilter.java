package com.tenantflow.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * The single place tenant identity is established. After the JWT is
 * validated by the resource-server filter, this filter copies the
 * {@code tenant_id} claim into the {@code X-Tenant-ID} header that
 * downstream services read via {@code TenantContextFilter}. A client
 * supplied {@code X-Tenant-ID} is overwritten — it is never trusted.
 * Unauthenticated routes (/auth/**) pass through without a tenant.
 */
@Component
public class TenantPropagationFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .flatMap(context -> {
                    Object principal = context.getAuthentication() == null
                            ? null : context.getAuthentication().getPrincipal();
                    if (principal instanceof Jwt jwt && jwt.getClaimAsString("tenant_id") != null) {
                        ServerHttpRequest mutated = exchange.getRequest().mutate()
                                .header("X-Tenant-ID", jwt.getClaimAsString("tenant_id"))
                                .build();
                        return chain.filter(exchange.mutate().request(mutated).build());
                    }
                    return chain.filter(exchange);
                })
                .switchIfEmpty(chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
