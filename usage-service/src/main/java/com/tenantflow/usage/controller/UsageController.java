package com.tenantflow.usage.controller;

import com.tenantflow.common.context.TenantContext;
import com.tenantflow.common.web.ApiResponse;
import com.tenantflow.usage.model.TenantUsage;
import com.tenantflow.usage.service.UsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/usage")
@RequiredArgsConstructor
public class UsageController {

    private final UsageService usageService;

    public record UsageResponse(String tenantId, String month, String eventType, long count) {
        static UsageResponse from(TenantUsage u) {
            return new UsageResponse(u.getTenantId(), u.getMonth(), u.getEventType(), u.getCount());
        }
    }

    /**
     * A tenant may only read its own usage. The path tenant must match
     * the tenant in context (from the JWT) — otherwise 403.
     */
    @GetMapping("/{tenantId}")
    public ApiResponse<List<UsageResponse>> monthlyUsage(
            @PathVariable String tenantId,
            @RequestParam(required = false) String month) {
        if (!tenantId.equals(TenantContext.getTenantId())) {
            throw new AccessDeniedException("Cannot read another tenant's usage");
        }
        return ApiResponse.ok(usageService.monthlyUsage(tenantId, month).stream()
                .map(UsageResponse::from).toList());
    }
}
