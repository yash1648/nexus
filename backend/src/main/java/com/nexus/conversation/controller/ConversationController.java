package com.nexus.conversation.controller;

import com.nexus.common.response.ApiResponse;
import com.nexus.conversation.dto.ConversationDtos;
import com.nexus.conversation.service.ConversationService;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

/**
 * Conversation and chat endpoints.
 */
@RestController
@RequestMapping("/api/v1")
public class ConversationController {

    private final ConversationService conversationService;
    private final KnowledgeSpaceService spaceService;

    public ConversationController(ConversationService conversationService,
                                   KnowledgeSpaceService spaceService) {
        this.conversationService = conversationService;
        this.spaceService = spaceService;
    }

    @PostMapping("/spaces/{spaceId}/conversations")
    public ApiResponse<ConversationDtos.ConversationResponse> create(
            @PathVariable UUID spaceId,
            @RequestBody ConversationDtos.ConversationRequest request) {
        spaceService.getOwned(spaceId);
        return ApiResponse.created(conversationService.create(spaceId, request.title()));
    }

    @GetMapping("/spaces/{spaceId}/conversations")
    public ApiResponse<List<ConversationDtos.ConversationResponse>> list(
            @PathVariable UUID spaceId) {
        spaceService.getAccessible(spaceId);
        return ApiResponse.ok(conversationService.listBySpace(spaceId));
    }

    @GetMapping("/conversations/{conversationId}")
    public ApiResponse<ConversationDtos.ConversationResponse> get(
            @PathVariable UUID conversationId) {
        return ApiResponse.ok(conversationService.get(conversationId));
    }

    @PatchMapping("/conversations/{conversationId}")
    public ApiResponse<ConversationDtos.ConversationResponse> update(
            @PathVariable UUID conversationId,
            @RequestBody ConversationDtos.ConversationRequest request) {
        return ApiResponse.ok(conversationService.update(conversationId, request.title()));
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ApiResponse<Void> delete(@PathVariable UUID conversationId) {
        conversationService.delete(conversationId);
        return ApiResponse.noContent();
    }

    @GetMapping("/conversations/{conversationId}/documents")
    public ApiResponse<ConversationDtos.SourceSelectionResponse> getSources(
            @PathVariable UUID conversationId) {
        return ApiResponse.ok(conversationService.getSources(conversationId));
    }

    @PutMapping("/conversations/{conversationId}/documents")
    public ApiResponse<ConversationDtos.SourceSelectionResponse> setSources(
            @PathVariable UUID conversationId,
            @RequestBody ConversationDtos.SourceSelectionRequest request) {
        return ApiResponse.ok(conversationService.setSources(conversationId, request.documentIds()));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ApiResponse<List<ConversationDtos.MessageResponse>> getMessages(
            @PathVariable UUID conversationId) {
        return ApiResponse.ok(conversationService.getMessages(conversationId));
    }

    /**
     * Streaming chat endpoint using Server-Sent Events.
     * Returns a flux of SSE events: message.start, message.delta, citation, message.complete, message.error
     */
    @GetMapping(value = "/conversations/{conversationId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> stream(
            @PathVariable UUID conversationId,
            @RequestParam String question,
            @RequestParam(required = false) List<UUID> documentIds) {
        return conversationService.streamAnswer(conversationId, question, documentIds)
                .map(event -> ServerSentEvent.builder(event.data())
                        .event(event.type())
                        .id(event.id())
                        .build());
    }
}