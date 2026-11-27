package com.tenantflow.workflow.controller;

import com.tenantflow.common.web.ApiResponse;
import com.tenantflow.workflow.dto.WorkItemDtos.CreateWorkItemRequest;
import com.tenantflow.workflow.dto.WorkItemDtos.TransitionRequest;
import com.tenantflow.workflow.dto.WorkItemDtos.WorkItemResponse;
import com.tenantflow.workflow.model.WorkItemStatus;
import com.tenantflow.workflow.service.WorkItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/workflows")
@RequiredArgsConstructor
public class WorkItemController {

    private final WorkItemService workItemService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WorkItemResponse> create(
            @Valid @RequestBody CreateWorkItemRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ApiResponse.ok(WorkItemResponse.from(workItemService.create(request, idempotencyKey)));
    }

    @GetMapping("/{id}")
    public ApiResponse<WorkItemResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(WorkItemResponse.from(workItemService.get(id)));
    }

    @GetMapping
    public ApiResponse<Page<WorkItemResponse>> list(
            @RequestParam(required = false) WorkItemStatus status,
            @RequestParam(required = false) String assigneeEmail,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.ok(workItemService.list(status, assigneeEmail, pageable).map(WorkItemResponse::from));
    }

    @PostMapping("/{id}/transition")
    public ApiResponse<WorkItemResponse> transition(
            @PathVariable UUID id,
            @Valid @RequestBody TransitionRequest request) {
        return ApiResponse.ok(WorkItemResponse.from(workItemService.transition(id, request)));
    }
}
