package com.tenantflow.tenant.controller;

import com.tenantflow.common.web.ApiResponse;
import com.tenantflow.tenant.model.Tenant;
import com.tenantflow.tenant.service.TenantService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    public record CreateTenantRequest(@NotBlank String name, @NotBlank String slug, Tenant.Plan plan) {
    }

    public record TenantResponse(UUID id, String slug, String name, Tenant.Plan plan, Tenant.TenantStatus status) {
        static TenantResponse from(Tenant t) {
            return new TenantResponse(t.getId(), t.getSlug(), t.getName(), t.getPlan(), t.getStatus());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TenantResponse> create(@Valid @RequestBody CreateTenantRequest request) {
        return ApiResponse.ok(TenantResponse.from(
                tenantService.createTenant(request.name(), request.slug(), request.plan())));
    }

    @GetMapping("/{slug}")
    public ApiResponse<TenantResponse> getBySlug(@PathVariable String slug) {
        return ApiResponse.ok(TenantResponse.from(tenantService.getBySlug(slug)));
    }

    @GetMapping("/id/{id}")
    public ApiResponse<TenantResponse> getById(@PathVariable UUID id) {
        return ApiResponse.ok(TenantResponse.from(tenantService.getById(id)));
    }
}
