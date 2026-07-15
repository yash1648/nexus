package com.nexus.document.controller;

import com.nexus.common.response.ApiResponse;
import com.nexus.document.dto.DocumentDtos;
import com.nexus.document.entity.Document;
import com.nexus.document.service.DocumentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static com.nexus.document.dto.DocumentDtos.*;

@RestController
@RequestMapping("/api/v1")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/spaces/{spaceId}/documents")
    public ResponseEntity<ApiResponse<DocumentResponse>> upload(
            @PathVariable UUID spaceId,
            @RequestParam("file") MultipartFile file) {
        Document doc = documentService.upload(spaceId, file);
        return ResponseEntity.status(202).body(ApiResponse.created(toDto(doc)));
    }

    @GetMapping("/spaces/{spaceId}/documents")
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> list(
            @PathVariable UUID spaceId) {
        List<DocumentResponse> list = documentService.listBySpace(spaceId)
                .stream().map(DocumentController::toDto).toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/documents/{documentId}")
    public ResponseEntity<ApiResponse<DocumentResponse>> get(
            @PathVariable UUID documentId) {
        return ResponseEntity.ok(ApiResponse.ok(toDto(documentService.getAccessible(documentId))));
    }

    @GetMapping("/documents/{documentId}/status")
    public ResponseEntity<ApiResponse<DocumentStatusResponse>> status(
            @PathVariable UUID documentId) {
        Document doc = documentService.getAccessible(documentId);
        return ResponseEntity.ok(ApiResponse.ok(new DocumentStatusResponse(
                doc.getId(), doc.getStatus().name(), doc.getFailureReason(),
                doc.getPageCount(), doc.getChunkCount(), doc.getProcessedAt())));
    }

    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID documentId) {
        documentService.delete(documentId);
        return ResponseEntity.noContent().build();
    }

    private static DocumentResponse toDto(Document d) {
        return new DocumentResponse(
                d.getId(), d.getKnowledgeSpaceId(), d.getOriginalFilename(),
                d.getMimeType(), d.getFileSize(), d.getStatus().name(),
                d.getPageCount(), d.getChunkCount(), d.getFailureReason(),
                d.getUploadedAt(), d.getProcessedAt());
    }
}
