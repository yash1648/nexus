package com.nexus.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class KnowledgeSpaceDtos {

    private KnowledgeSpaceDtos() {}

    public record CreateKnowledgeSpaceRequest(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 2000) String description,
            @Size(max = 8000) String systemPrompt
    ) {}

    public record UpdateKnowledgeSpaceRequest(
            @Size(max = 128) String name,
            @Size(max = 2000) String description,
            @Size(max = 8000) String systemPrompt
    ) {}

    public record KnowledgeSpaceResponse(
            UUID id,
            UUID workspaceId,
            String name,
            String description,
            String systemPrompt,
            int documentCount,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
