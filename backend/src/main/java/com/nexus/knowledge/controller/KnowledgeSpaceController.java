package com.nexus.knowledge.controller;

import com.nexus.common.response.ApiResponse;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.knowledge.dto.KnowledgeSpaceDtos;
import com.nexus.knowledge.entity.KnowledgeSpace;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import com.nexus.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.nexus.knowledge.dto.KnowledgeSpaceDtos.*;

@RestController
@RequestMapping("/api/v1")
public class KnowledgeSpaceController {

    private final KnowledgeSpaceService spaceService;
    private final WorkspaceService workspaceService;
    private final DocumentRepository documentRepository;

    public KnowledgeSpaceController(KnowledgeSpaceService spaceService,
                                    WorkspaceService workspaceService,
                                    DocumentRepository documentRepository) {
        this.spaceService = spaceService;
        this.workspaceService = workspaceService;
        this.documentRepository = documentRepository;
    }

    @PostMapping("/workspaces/{workspaceId}/spaces")
    public ResponseEntity<ApiResponse<KnowledgeSpaceResponse>> create(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody CreateKnowledgeSpaceRequest req) {
        return ResponseEntity.status(201)
                .body(ApiResponse.created(toDto(spaceService.create(workspaceId, req))));
    }

    @GetMapping("/workspaces/{workspaceId}/spaces")
    public ResponseEntity<ApiResponse<List<KnowledgeSpaceResponse>>> list(
            @PathVariable UUID workspaceId) {
        List<KnowledgeSpaceResponse> list = spaceService.listByWorkspace(workspaceId)
                .stream().map(this::toDto).toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/spaces")
    public ResponseEntity<ApiResponse<List<KnowledgeSpaceResponse>>> listAll() {
        var workspaces = workspaceService.listForCurrentUser();
        List<KnowledgeSpaceResponse> list = workspaces.stream()
                .flatMap(ws -> spaceService.listByWorkspace(ws.getId()).stream())
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/spaces")
    public ResponseEntity<ApiResponse<KnowledgeSpaceResponse>> createDefault(
            @Valid @RequestBody CreateKnowledgeSpaceRequest req) {
        var workspaces = workspaceService.listForCurrentUser();
        if (workspaces.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.of(400, "no workspace found", null));
        }
        UUID workspaceId = workspaces.getFirst().getId();
        return ResponseEntity.status(201)
                .body(ApiResponse.created(toDto(spaceService.create(workspaceId, req))));
    }

    @GetMapping("/spaces/{spaceId}")
    public ResponseEntity<ApiResponse<KnowledgeSpaceResponse>> get(@PathVariable UUID spaceId) {
        return ResponseEntity.ok(ApiResponse.ok(toDto(spaceService.getAccessible(spaceId))));
    }

    @PatchMapping("/spaces/{spaceId}")
    public ResponseEntity<ApiResponse<KnowledgeSpaceResponse>> update(
            @PathVariable UUID spaceId,
            @Valid @RequestBody UpdateKnowledgeSpaceRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(toDto(spaceService.update(spaceId, req))));
    }

    @DeleteMapping("/spaces/{spaceId}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID spaceId) {
        spaceService.delete(spaceId);
        return ResponseEntity.noContent().build();
    }

    private KnowledgeSpaceResponse toDto(KnowledgeSpace s) {
        int docCount = (int) documentRepository.countByKnowledgeSpaceId(s.getId());
        return new KnowledgeSpaceResponse(
                s.getId(), s.getWorkspaceId(), s.getName(), s.getDescription(),
                s.getSystemPrompt(), docCount, s.getCreatedAt(), s.getUpdatedAt());
    }
}
