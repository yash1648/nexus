package com.nexus.conversation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.ai.rag.NexusRagService;
import com.nexus.ai.rag.citation.NexusCitationValidator.ValidCitation;
import com.nexus.conversation.entity.Conversation;
import com.nexus.conversation.entity.Message;
import com.nexus.conversation.entity.MessageCitation;
import com.nexus.conversation.repository.ConversationRepository;
import com.nexus.conversation.repository.MessageCitationRepository;
import com.nexus.conversation.repository.MessageRepository;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Regression lock for F1: citations returned by the RAG pipeline must be
 * (a) emitted as an SSE "citation" event and (b) persisted as MessageCitation rows.
 * This is the durable unit-level replacement for the ephemeral qa/e2e.sh 4.4 check.
 */
class ConversationServiceTest {

    private ConversationRepository conversationRepository;
    private MessageRepository messageRepository;
    private MessageCitationRepository citationRepository;
    private DocumentRepository documentRepository;
    private KnowledgeSpaceService spaceService;
    private NexusRagService ragService;
    private ConversationService service;

    @BeforeEach
    void setUp() {
        conversationRepository = mock(ConversationRepository.class);
        messageRepository = mock(MessageRepository.class);
        citationRepository = mock(MessageCitationRepository.class);
        documentRepository = mock(DocumentRepository.class);
        spaceService = mock(KnowledgeSpaceService.class);
        ragService = mock(NexusRagService.class);
        service = new ConversationService(
                conversationRepository, messageRepository, citationRepository,
                documentRepository, spaceService, ragService, new ObjectMapper());
    }

    @Test
    void streamAnswer_EmitsCitationEventAndPersists_WhenRagReturnsCitations() {
        UUID spaceId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        UUID chunkId = UUID.randomUUID();

        Conversation conv = new Conversation();
        conv.setId(convId);
        conv.setKnowledgeSpaceId(spaceId);
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(conv));
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of());
        // repo assigns an id on save so downstream event id + persist key are non-null
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        ValidCitation vc = new ValidCitation(
                1, chunkId, docId, "doc.txt", 1, "Intro",
                "Nexus uses PostgreSQL with PGVector.");
        NexusRagService.RagResult result = new NexusRagService.RagResult(
                "Nexus uses PostgreSQL with the PGVector extension [Source 1].", List.of(vc));
        when(ragService.answer(any(), any(), any(), anyList())).thenReturn(result);

        List<ConversationService.SseEvent> events =
                service.streamAnswer(convId, "What database?", List.of()).collectList().block();

        assertNotNull(events, "stream produced events");
        ConversationService.SseEvent citationEvent = events.stream()
                .filter(e -> "citation".equals(e.type()))
                .findFirst().orElse(null);
        assertNotNull(citationEvent, "expected a citation SSE event");
        assertTrue(citationEvent.data().contains("\"documentName\":\"doc.txt\""),
                "citation payload should carry the source document name");
        assertTrue(citationEvent.data().contains("\"number\":1"),
                "citation payload should carry citation number 1");

        // (b) persist path — one MessageCitation row per cited source
        ArgumentCaptor<MessageCitation> cap = ArgumentCaptor.forClass(MessageCitation.class);
        verify(citationRepository, times(1)).save(cap.capture());
        MessageCitation saved = cap.getValue();
        assertEquals(docId, saved.getDocumentId());
        assertEquals(1, saved.getCitationNumber());
        assertEquals("Nexus uses PostgreSQL with PGVector.", saved.getQuote());
    }

    @Test
    void streamAnswer_NoCitationEvent_WhenRagReturnsNoCitations() {
        UUID spaceId = UUID.randomUUID();
        UUID convId = UUID.randomUUID();

        Conversation conv = new Conversation();
        conv.setId(convId);
        conv.setKnowledgeSpaceId(spaceId);
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(conv));
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of());
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        NexusRagService.RagResult result = new NexusRagService.RagResult(
                "I don't know.", List.of());
        when(ragService.answer(any(), any(), any(), anyList())).thenReturn(result);

        List<ConversationService.SseEvent> events =
                service.streamAnswer(convId, "?", List.of()).collectList().block();

        assertNotNull(events);
        boolean hasCitation = events.stream().anyMatch(e -> "citation".equals(e.type()));
        assertFalse(hasCitation, "no citation event when RAG returns no citations");
        verify(citationRepository, never()).save(any());
    }
}
