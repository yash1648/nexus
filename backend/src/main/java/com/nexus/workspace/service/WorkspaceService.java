package com.nexus.workspace.service;

import com.nexus.auth.security.SecurityUtils;
import com.nexus.common.exception.ForbiddenException;
import com.nexus.common.exception.NotFoundException;
import com.nexus.workspace.dto.WorkspaceDtos;
import com.nexus.workspace.entity.Workspace;
import com.nexus.workspace.repository.WorkspaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Workspace CRUD with ownership authorization.
 *
 * <p>Every access to a workspace verifies the requesting user is the owner
 * (workspace membership is reserved for future collaboration — see spec §7).
 */
@Service
@Transactional(readOnly = true)
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;

    public WorkspaceService(WorkspaceRepository workspaceRepository) {
        this.workspaceRepository = workspaceRepository;
    }

    @Transactional
    public Workspace create(WorkspaceDtos.CreateWorkspaceRequest req) {
        return create(req, SecurityUtils.currentUserId());
    }

    @Transactional
    public Workspace create(WorkspaceDtos.CreateWorkspaceRequest req, UUID ownerId) {
        Workspace ws = new Workspace();
        ws.setName(req.name());
        ws.setDescription(req.description());
        ws.setOwnerId(ownerId);
        return workspaceRepository.save(ws);
    }

    public List<Workspace> listForCurrentUser() {
        return workspaceRepository.findByOwnerIdOrderByUpdatedAtDesc(SecurityUtils.currentUserId());
    }

    /** Loads a workspace the caller is allowed to see, else 404/403. */
    public Workspace getAccessible(UUID workspaceId) {
        Workspace ws = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new NotFoundException("workspace not found"));
        if (!ws.getOwnerId().equals(SecurityUtils.currentUserId())) {
            // Don't leak existence: report as not found.
            throw new NotFoundException("workspace not found");
        }
        return ws;
    }

    /** Loads a workspace and enforces that the caller owns it (for mutations). */
    public Workspace getOwned(UUID workspaceId) {
        Workspace ws = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new NotFoundException("workspace not found"));
        if (!ws.getOwnerId().equals(SecurityUtils.currentUserId())) {
            throw new ForbiddenException("not allowed to modify this workspace");
        }
        return ws;
    }

    @Transactional
    public Workspace update(UUID workspaceId, WorkspaceDtos.UpdateWorkspaceRequest req) {
        Workspace ws = getOwned(workspaceId);
        if (req.name() != null && !req.name().isBlank()) {
            ws.setName(req.name());
        }
        if (req.description() != null) {
            ws.setDescription(req.description());
        }
        return workspaceRepository.save(ws);
    }

    @Transactional
    public void delete(UUID workspaceId) {
        Workspace ws = getOwned(workspaceId);
        workspaceRepository.delete(ws);
    }
}
