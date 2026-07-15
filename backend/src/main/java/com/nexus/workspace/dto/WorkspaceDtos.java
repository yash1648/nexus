package com.nexus.workspace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class WorkspaceDtos {

    private WorkspaceDtos() {}

    public record CreateWorkspaceRequest(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 2000) String description
    ) {}

    public record UpdateWorkspaceRequest(
            @Size(max = 128) String name,
            @Size(max = 2000) String description
    ) {}

    public record WorkspaceResponse(
            UUID id,
            UUID ownerId,
            String name,
            String description,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
