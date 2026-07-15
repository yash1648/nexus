package com.nexus.dashboard.service;

import com.nexus.conversation.dto.ConversationDtos;
import com.nexus.conversation.repository.ConversationRepository;
import com.nexus.conversation.service.ConversationService;
import com.nexus.dashboard.dto.DashboardDtos;
import com.nexus.document.dto.DocumentDtos;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.knowledge.entity.KnowledgeSpace;
import com.nexus.knowledge.repository.KnowledgeSpaceRepository;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import com.nexus.workspace.service.WorkspaceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final WorkspaceService workspaceService;
    private final KnowledgeSpaceRepository spaceRepository;
    private final KnowledgeSpaceService spaceService;
    private final DocumentRepository documentRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationService conversationService;

    public DashboardService(WorkspaceService workspaceService,
                            KnowledgeSpaceRepository spaceRepository,
                            KnowledgeSpaceService spaceService,
                            DocumentRepository documentRepository,
                            ConversationRepository conversationRepository,
                            ConversationService conversationService) {
        this.workspaceService = workspaceService;
        this.spaceRepository = spaceRepository;
        this.spaceService = spaceService;
        this.documentRepository = documentRepository;
        this.conversationRepository = conversationRepository;
        this.conversationService = conversationService;
    }

    public DashboardDtos.StatsResponse getStats() {
        var workspaces = workspaceService.listForCurrentUser();
        List<UUID> workspaceIds = workspaces.stream().map(ws -> ws.getId()).toList();

        // Get all spaces across all workspaces
        List<KnowledgeSpace> allSpaces = new ArrayList<>();
        for (UUID wsId : workspaceIds) {
            allSpaces.addAll(spaceRepository.findByWorkspaceIdOrderByUpdatedAtDesc(wsId));
        }
        List<UUID> spaceIds = allSpaces.stream().map(KnowledgeSpace::getId).toList();

        // Count totals
        int totalSpaces = allSpaces.size();
        int totalDocuments = 0;
        int totalConversations = 0;

        List<DocumentDtos.DocumentResponse> recentDocs = new ArrayList<>();
        List<ConversationDtos.ConversationResponse> recentConvs = new ArrayList<>();

        for (UUID spaceId : spaceIds) {
            totalDocuments += documentRepository.countByKnowledgeSpaceId(spaceId);

            var docs = documentRepository.findByKnowledgeSpaceIdOrderByUploadedAtDesc(spaceId).stream()
                    .limit(5)
                    .map(d -> new DocumentDtos.DocumentResponse(
                            d.getId(), d.getKnowledgeSpaceId(), d.getOriginalFilename(),
                            d.getMimeType(), d.getFileSize(), d.getStatus().name(),
                            d.getPageCount(), d.getChunkCount(), d.getFailureReason(),
                            d.getUploadedAt(), d.getProcessedAt()))
                    .toList();
            recentDocs.addAll(docs);

            var convs = conversationRepository.findByKnowledgeSpaceIdOrderByUpdatedAtDesc(spaceId);
            totalConversations += convs.size();

            var convDtos = convs.stream()
                    .limit(5)
                    .map(c -> {
                        int msgCount = 0; // counted lazily; exact count only for top-level response
                        return new ConversationDtos.ConversationResponse(
                                c.getId(), c.getKnowledgeSpaceId(), c.getTitle(),
                                msgCount, c.getCreatedAt(), c.getUpdatedAt());
                    })
                    .toList();
            recentConvs.addAll(convDtos);
        }

        // Sort combined lists by date, trim to 5
        recentDocs.sort(Comparator.comparing(DocumentDtos.DocumentResponse::uploadedAt).reversed());
        recentConvs.sort(Comparator.comparing(ConversationDtos.ConversationResponse::createdAt).reversed());

        if (recentDocs.size() > 5) recentDocs = recentDocs.subList(0, 5);
        if (recentConvs.size() > 5) recentConvs = recentConvs.subList(0, 5);

        return new DashboardDtos.StatsResponse(
                totalSpaces, totalDocuments, totalConversations,
                recentDocs, recentConvs);
    }
}
