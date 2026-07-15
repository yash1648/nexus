package com.nexus.knowledge.service;

import com.nexus.common.exception.NotFoundException;
import com.nexus.knowledge.dto.KnowledgeSpaceDtos;
import com.nexus.knowledge.entity.KnowledgeSpace;
import com.nexus.knowledge.repository.KnowledgeSpaceRepository;
import com.nexus.workspace.service.WorkspaceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Knowledge-space CRUD. All access is gated through workspace ownership
 * (delegated to {@link WorkspaceService#getOwned(UUID)}).
 */
@Service
@Transactional(readOnly = true)
public class KnowledgeSpaceService {

    private final KnowledgeSpaceRepository spaceRepository;
    private final WorkspaceService workspaceService;

    public KnowledgeSpaceService(KnowledgeSpaceRepository spaceRepository, WorkspaceService workspaceService) {
        this.spaceRepository = spaceRepository;
        this.workspaceService = workspaceService;
    }

    @Transactional
    public KnowledgeSpace create(UUID workspaceId, KnowledgeSpaceDtos.CreateKnowledgeSpaceRequest req) {
        workspaceService.getOwned(workspaceId); // verify ownership
        KnowledgeSpace space = new KnowledgeSpace();
        space.setWorkspaceId(workspaceId);
        space.setName(req.name());
        space.setDescription(req.description());
        space.setSystemPrompt(req.systemPrompt());
        return spaceRepository.save(space);
    }

    public List<KnowledgeSpace> listByWorkspace(UUID workspaceId) {
        workspaceService.getAccessible(workspaceId);
        return spaceRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);
    }

    /** Load by id, verifying workspace ownership. */
    public KnowledgeSpace getAccessible(UUID spaceId) {
        KnowledgeSpace space = spaceRepository.findById(spaceId)
                .orElseThrow(() -> new NotFoundException("knowledge space not found"));
        workspaceService.getOwned(space.getWorkspaceId());
        return space;
    }

    /** Load by id, enforcing workspace ownership for mutations. */
    public KnowledgeSpace getOwned(UUID spaceId) {
        KnowledgeSpace space = spaceRepository.findById(spaceId)
                .orElseThrow(() -> new NotFoundException("knowledge space not found"));
        workspaceService.getOwned(space.getWorkspaceId());
        return space;
    }

    @Transactional
    public KnowledgeSpace update(UUID spaceId, KnowledgeSpaceDtos.UpdateKnowledgeSpaceRequest req) {
        KnowledgeSpace space = getOwned(spaceId);
        if (req.name() != null && !req.name().isBlank()) space.setName(req.name());
        if (req.description() != null) space.setDescription(req.description());
        if (req.systemPrompt() != null) space.setSystemPrompt(req.systemPrompt());
        return spaceRepository.save(space);
    }

    @Transactional
    public void delete(UUID spaceId) {
        KnowledgeSpace space = getOwned(spaceId);
        spaceRepository.delete(space);
    }
}
