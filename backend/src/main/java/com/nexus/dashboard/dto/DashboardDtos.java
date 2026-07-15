package com.nexus.dashboard.dto;

import com.nexus.conversation.dto.ConversationDtos;
import com.nexus.document.dto.DocumentDtos;

import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {}

    public record StatsResponse(
            int totalSpaces,
            int totalDocuments,
            int totalConversations,
            List<DocumentDtos.DocumentResponse> recentDocuments,
            List<ConversationDtos.ConversationResponse> recentConversations
    ) {}
}
