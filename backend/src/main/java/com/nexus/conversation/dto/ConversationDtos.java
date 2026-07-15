package com.nexus.conversation.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class ConversationDtos {

    public record ConversationRequest(
            String title
    ) {}

    public record ConversationResponse(
            UUID id,
            UUID knowledgeSpaceId,
            String title,
            int messageCount,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record MessageRequest(
            String content
    ) {}

    public record MessageResponse(
            UUID id,
            UUID conversationId,
            String role,
            String content,
            String model,
            Instant createdAt,
            List<CitationResponse> citations
    ) {}

    public record CitationResponse(
            int number,
            UUID documentId,
            String documentName,
            UUID chunkId,
            Integer pageNumber,
            String quote,
            Double similarityScore
    ) {}

    public record SourceSelectionRequest(
            List<UUID> documentIds
    ) {}

    public record SourceSelectionResponse(
            List<UUID> documentIds
    ) {}
}