package com.nexus.workspace.controller;

import com.nexus.common.response.ApiResponse;
import com.nexus.workspace.dto.WorkspaceDtos;
import com.nexus.workspace.entity.Workspace;
import com.nexus.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.nexus.workspace.dto.WorkspaceDtos.*;

@RestController
@RequestMapping("/api/v1/workspaces")
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkspaceResponse>> create(
            @Valid @RequestBody CreateWorkspaceRequest req) {
        Workspace ws = workspaceService.create(req);
        return ResponseEntity.status(201).body(ApiResponse.created(toDto(ws)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkspaceResponse>>> list() {
        List<WorkspaceResponse> list = workspaceService.listForCurrentUser()
                .stream().map(WorkspaceController::toDto).toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/{workspaceId}")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> get(
            @PathVariable UUID workspaceId) {
        return ResponseEntity.ok(ApiResponse.ok(toDto(workspaceService.getAccessible(workspaceId))));
    }

    @PatchMapping("/{workspaceId}")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> update(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody UpdateWorkspaceRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(toDto(workspaceService.update(workspaceId, req))));
    }

    @DeleteMapping("/{workspaceId}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID workspaceId) {
        workspaceService.delete(workspaceId);
        return ResponseEntity.noContent().build();
    }

    private static WorkspaceResponse toDto(Workspace ws) {
        return new WorkspaceResponse(
                ws.getId(), ws.getOwnerId(), ws.getName(), ws.getDescription(),
                ws.getCreatedAt(), ws.getUpdatedAt());
    }
}
