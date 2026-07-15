package com.nexus.document.dto;

import java.time.Instant;
import java.util.UUID;

public final class DocumentDtos {

    private DocumentDtos() {}

    public record DocumentResponse(
            UUID id,
            UUID knowledgeSpaceId,
            String originalFilename,
            String mimeType,
            Long fileSize,
            String status,
            Integer pageCount,
            Integer chunkCount,
            String failureReason,
            Instant uploadedAt,
            Instant processedAt
    ) {}

    public record DocumentStatusResponse(
            UUID id,
            String status,
            String failureReason,
            Integer pageCount,
            Integer chunkCount,
            Instant processedAt
    ) {}
}
