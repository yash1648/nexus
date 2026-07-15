package com.nexus.conversation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.ai.rag.NexusRagService;
import com.nexus.ai.rag.citation.NexusCitationValidator.ValidCitation;
import com.nexus.common.exception.NotFoundException;
import com.nexus.conversation.dto.ConversationDtos;
import com.nexus.conversation.entity.Conversation;
import com.nexus.conversation.entity.Message;
import com.nexus.conversation.entity.MessageCitation;
import com.nexus.conversation.repository.ConversationRepository;
import com.nexus.conversation.repository.MessageCitationRepository;
import com.nexus.conversation.repository.MessageRepository;
import com.nexus.document.entity.Document;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Conversation and message management service.
 */
@Service
public class ConversationService {

    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final MessageCitationRepository citationRepository;
    private final DocumentRepository documentRepository;
    private final KnowledgeSpaceService spaceService;
    private final NexusRagService ragService;
    private final ObjectMapper objectMapper;

    public ConversationService(ConversationRepository conversationRepository,
                                MessageRepository messageRepository,
                                MessageCitationRepository citationRepository,
                                DocumentRepository documentRepository,
                                KnowledgeSpaceService spaceService,
                                NexusRagService ragService,
                                ObjectMapper objectMapper) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.citationRepository = citationRepository;
        this.documentRepository = documentRepository;
        this.spaceService = spaceService;
        this.ragService = ragService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ConversationDtos.ConversationResponse create(UUID knowledgeSpaceId, String title) {
        spaceService.getOwned(knowledgeSpaceId);

        Conversation conv = new Conversation();
        conv.setKnowledgeSpaceId(knowledgeSpaceId);
        conv.setTitle(title != null && !title.isBlank() ? title : "New Conversation");
        conv = conversationRepository.save(conv);

        log.info("Created conversation {} in space {}", conv.getId(), knowledgeSpaceId);
        return toDto(conv);
    }

    public List<ConversationDtos.ConversationResponse> listBySpace(UUID knowledgeSpaceId) {
        spaceService.getAccessible(knowledgeSpaceId);
        return conversationRepository.findByKnowledgeSpaceIdOrderByUpdatedAtDesc(knowledgeSpaceId)
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    public ConversationDtos.ConversationResponse get(UUID conversationId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getAccessible(conv.getKnowledgeSpaceId());
        return toDto(conv);
    }

    @Transactional
    public ConversationDtos.ConversationResponse update(UUID conversationId, String title) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getOwned(conv.getKnowledgeSpaceId());

        if (title != null && !title.isBlank()) {
            conv.setTitle(title);
        }
        conv.setUpdatedAt(Instant.now());
        conversationRepository.save(conv);
        return toDto(conv);
    }

    @Transactional
    public void delete(UUID conversationId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getOwned(conv.getKnowledgeSpaceId());

        // Delete messages and citations (cascade should handle this, but be explicit)
        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.delete(conv);
        log.info("Deleted conversation {}", conversationId);
    }

    public ConversationDtos.SourceSelectionResponse getSources(UUID conversationId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getAccessible(conv.getKnowledgeSpaceId());

        // Get selected document IDs for this conversation
        List<UUID> docIds = new ArrayList<>(); // TODO: implement conversation-documents join table query
        return new ConversationDtos.SourceSelectionResponse(docIds);
    }

    @Transactional
    public ConversationDtos.SourceSelectionResponse setSources(UUID conversationId, List<UUID> documentIds) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getOwned(conv.getKnowledgeSpaceId());

        // Validate document IDs belong to the same knowledge space
        if (documentIds != null) {
            for (UUID docId : documentIds) {
                Document doc = documentRepository.findById(docId)
                        .orElseThrow(() -> new NotFoundException("document not found: " + docId));
                if (!doc.getKnowledgeSpaceId().equals(conv.getKnowledgeSpaceId())) {
                    throw new IllegalArgumentException("Document " + docId + " not in this conversation's knowledge space");
                }
            }
        }

        // TODO: Update conversation-documents join table
        return new ConversationDtos.SourceSelectionResponse(documentIds);
    }

    public List<ConversationDtos.MessageResponse> getMessages(UUID conversationId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getAccessible(conv.getKnowledgeSpaceId());

        List<Message> messages = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
        return messages.stream().map(this::toMessageDto).collect(Collectors.toList());
    }

    /**
     * Stream an answer for a question in a conversation using SSE.
     */
    public Flux<SseEvent> streamAnswer(UUID conversationId, String question, List<UUID> documentIds) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("conversation not found"));
        spaceService.getAccessible(conv.getKnowledgeSpaceId());

        // Persist user message
        Message userMsg = new Message();
        userMsg.setConversationId(conversationId);
        userMsg.setRole(Message.MessageRole.USER);
        userMsg.setContent(question);
        userMsg = messageRepository.save(userMsg);

        // Capture final variables for lambda
        final UUID userMsgId = userMsg.getId();
        final String userMsgIdStr = userMsgId.toString();

        // Emit message.started event
        return Flux.create(sink -> {
            sink.next(new SseEvent("message.started", userMsgIdStr, ""));

            // Build history for context
            List<Message> history = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
            List<NexusRagService.ConversationMessage> ragHistory = history.stream()
                    .filter(m -> !m.getId().equals(userMsgId))
                    .map(m -> new NexusRagService.ConversationMessage(
                            m.getRole().name().toLowerCase(), m.getContent()))
                    .collect(Collectors.toList());

            // Get RAG answer
            String answer;
            List<ValidCitation> citations;
            try {
                NexusRagService.RagResult result = ragService.answer(conv.getKnowledgeSpaceId(), question, documentIds, ragHistory);
                answer = result.answer();
                citations = result.citations();
            } catch (Exception e) {
                log.error("RAG error", e);
                sink.next(new SseEvent("message.error", userMsgIdStr, "Error: " + e.getMessage()));
                sink.complete();
                return;
            }

            // Persist assistant message
            Message assistantMsg = new Message();
            assistantMsg.setConversationId(conversationId);
            assistantMsg.setRole(Message.MessageRole.ASSISTANT);
            assistantMsg.setContent(answer);
            assistantMsg = messageRepository.save(assistantMsg);

            final String assistantMsgIdStr = assistantMsg.getId().toString();

            if (citations != null && !citations.isEmpty()) {
                persistCitations(assistantMsg, citations);
                try {
                    sink.next(new SseEvent("citation", assistantMsgIdStr,
                            objectMapper.writeValueAsString(buildCitationResponses(citations))));
                } catch (Exception ex) {
                    log.warn("Failed to serialize citations for SSE", ex);
                }
            }

            // Stream the answer in chunks (simulated streaming)
            String[] words = answer.split("(\\s+)");
            StringBuilder partial = new StringBuilder();
            for (int i = 0; i < words.length; i++) {
                partial.append(words[i]).append(i < words.length - 1 ? " " : "");
                sink.next(new SseEvent("message.delta", assistantMsgIdStr, partial.toString()));
                try { Thread.sleep(20); } catch (InterruptedException ignored) {}
            }

            // Emit completion
            sink.next(new SseEvent("message.completed", assistantMsgIdStr, answer));
            sink.complete();
        });
    }

    private ConversationDtos.ConversationResponse toDto(Conversation c) {
        int msgCount = messageRepository.findByConversationIdOrderByCreatedAtAsc(c.getId()).size();
        return new ConversationDtos.ConversationResponse(
                c.getId(), c.getKnowledgeSpaceId(), c.getTitle(), msgCount, c.getCreatedAt(), c.getUpdatedAt());
    }

    private ConversationDtos.MessageResponse toMessageDto(Message m) {
        List<MessageCitation> citations = citationRepository.findByMessageId(m.getId());
        List<ConversationDtos.CitationResponse> citationDtos = citations.stream()
                .map(c -> {
                    String docName = c.getDocumentId() != null
                            ? documentRepository.findById(c.getDocumentId())
                                .map(Document::getOriginalFilename).orElse(null)
                            : null;
                    return new ConversationDtos.CitationResponse(
                            c.getCitationNumber(),
                            c.getDocumentId(),
                            docName,
                            c.getChunkId(),
                            c.getPageNumber(),
                            c.getQuote(),
                            c.getSimilarityScore());
                })
                .collect(Collectors.toList());

        return new ConversationDtos.MessageResponse(
                m.getId(), m.getConversationId(), m.getRole().name(), m.getContent(),
                m.getModel(), m.getCreatedAt(), citationDtos);
    }

    private List<ConversationDtos.CitationResponse> buildCitationResponses(List<ValidCitation> citations) {
        List<ConversationDtos.CitationResponse> list = new ArrayList<>();
        int n = 1;
        for (ValidCitation c : citations) {
            list.add(new ConversationDtos.CitationResponse(
                    n++,
                    c.documentId(),
                    c.documentName(),
                    c.chunkId(),
                    c.pageNumber() > 0 ? c.pageNumber() : null,
                    c.quote(),
                    null));
        }
        return list;
    }

    private void persistCitations(Message msg, List<ValidCitation> citations) {
        int n = 1;
        for (ValidCitation c : citations) {
            MessageCitation mc = new MessageCitation();
            mc.setMessageId(msg.getId());
            mc.setDocumentId(c.documentId());
            mc.setChunkId(c.chunkId());
            mc.setCitationNumber(n++);
            mc.setPageNumber(c.pageNumber() > 0 ? c.pageNumber() : null);
            mc.setQuote(c.quote());
            mc.setSimilarityScore(null);
            citationRepository.save(mc);
        }
    }

    /**
     * Simple SSE event wrapper.
     */
    public record SseEvent(String type, String id, String data) {}
}