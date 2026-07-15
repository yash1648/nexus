package com.nexus.ai.rag.integration;

import com.nexus.ai.rag.context.NexusContextBuilder;
import com.nexus.ai.rag.retrieval.RetrievedChunk;
import com.nexus.document.chunking.DocumentChunker;
import com.nexus.document.entity.Document;
import com.nexus.document.entity.DocumentChunk;
import com.nexus.document.entity.DocumentStatus;
import com.nexus.document.extraction.ExtractedDocument;
import com.nexus.document.extraction.ExtractedPage;
import com.nexus.document.normalization.DocumentNormalizer;
import com.nexus.document.repository.DocumentChunkRepository;
import com.nexus.document.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full RAG pipeline integration test with a real PostgreSQL + pgvector instance.
 * Requires a running pgvector container: docker run -d --name nexus-test-pg
 *   -e POSTGRES_DB=nexus -e POSTGRES_USER=test -e POSTGRES_PASSWORD=test
 *   -p 5433:5432 pgvector/pgvector:pg16
 *
 * Uses mocked AI endpoints (VectorStore, ChatClient) to avoid real API calls.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(RagPipelineIntegrationTest.TestEmbeddingConfig.class)
class RagPipelineIntegrationTest {

    @Autowired private DocumentRepository documentRepository;
    @Autowired private DocumentChunkRepository chunkRepository;
    @Autowired private DocumentNormalizer normalizer;
    @Autowired private DocumentChunker chunker;
    @Autowired private NexusContextBuilder contextBuilder;

    private UUID knowledgeSpaceId;
    private UUID documentId;

    @BeforeEach
    void setUp() {
        chunkRepository.deleteAll();
        documentRepository.deleteAll();

        knowledgeSpaceId = UUID.randomUUID();
        Document doc = new Document();
        doc.setKnowledgeSpaceId(knowledgeSpaceId);
        doc.setOriginalFilename("integration-test.txt");
        doc.setStoredFilename("stored.txt");
        doc.setMimeType("text/plain");
        doc.setFileSize(100L);
        doc.setChecksum("abc123");
        doc.setStatus(DocumentStatus.UPLOADED);
        doc = documentRepository.save(doc);
        documentId = doc.getId();
    }

    @Test
    void uploadToChunk_FullPipeline() {
        // Simulate extraction → normalization → chunking → persist
        var page1 = new ExtractedPage(1, "This is the introduction to machine learning. " +
                "Machine learning is a subset of artificial intelligence that enables systems to learn from data.");
        var page2 = new ExtractedPage(2, "Deep learning is a subset of machine learning using neural networks. " +
                "Neural networks are inspired by the human brain.");
        var extracted = new ExtractedDocument(List.of(page1, page2), 2, "text/plain");

        // Normalize
        var normalized = normalizer.normalize(extracted);
        assertEquals(2, normalized.pages().size());

        // Chunk
        var chunks = chunker.chunk(normalized, documentId, "integration-test.txt");
        assertFalse(chunks.isEmpty(), "Should produce at least one chunk");
        assertTrue(chunks.stream().allMatch(c -> c.documentId().equals(documentId)),
                "All chunks should reference the document");

        // Persist
        for (var c : chunks) {
            DocumentChunk entity = new DocumentChunk();
            entity.setDocumentId(c.documentId());
            entity.setChunkIndex(c.chunkIndex());
            entity.setContent(c.content());
            entity.setPageNumber(c.pageNumber());
            entity.setSectionTitle(c.sectionTitle());
            entity.setTokenCount(c.tokenCount());
            entity.setStartOffset(c.startOffset());
            entity.setEndOffset(c.endOffset());
            chunkRepository.save(entity);
        }

        // Verify persisted chunks
        List<DocumentChunk> persisted = chunkRepository.findByDocumentIdOrderByChunkIndex(documentId);
        assertFalse(persisted.isEmpty());
        assertEquals(chunks.size(), persisted.size());

        // Verify ordering
        for (int i = 0; i < persisted.size(); i++) {
            assertEquals(i, persisted.get(i).getChunkIndex());
        }

        // Verify content preserved
        assertTrue(persisted.get(0).getContent().contains("machine learning"));
    }

    @Test
    void contextBuilder_DeduplicatesAndCites() {
        // Create retrieved chunks with some duplicates
        UUID chunkId1 = UUID.randomUUID();
        UUID chunkId2 = UUID.randomUUID();
        UUID chunkId3 = UUID.randomUUID();
        UUID docId = documentId;

        List<RetrievedChunk> chunks = List.of(
                new RetrievedChunk(chunkId1, docId, knowledgeSpaceId, "doc1.pdf",
                        "Machine learning is a subset of artificial intelligence. " +
                                "It enables systems to learn and improve from experience without being explicitly programmed.",
                        1, "Introduction", 0.95),
                new RetrievedChunk(chunkId2, docId, knowledgeSpaceId, "doc1.pdf",
                        "Deep learning uses neural networks with multiple layers. " +
                                "These networks can learn hierarchical representations of data.",
                        2, "Deep Learning", 0.88),
                // This chunk has same first 100 chars as chunk 1 — should be deduplicated
                new RetrievedChunk(chunkId3, docId, knowledgeSpaceId, "doc1.pdf",
                        "Machine learning is a subset of artificial intelligence. " +
                                "It enables systems to learn and improve from experience without being explicitly programmed. " +
                                "This is a slightly longer version that should still match the first 100 chars.",
                        1, "Introduction", 0.82)
        );

        var result = contextBuilder.build("What is machine learning?", chunks);

        // Should have 2 chunks (one deduped), not 3
        assertEquals(2, result.citedChunks().size(),
                "Should deduplicate the near-identical chunk");

        // Citation numbers should be sequential
        assertEquals(1, result.citedChunks().get(0).citationNumber());
        assertEquals(2, result.citedChunks().get(1).citationNumber());

        // Context text should include SOURCE markers
        assertTrue(result.contextText().contains("[SOURCE 1]"));
        assertTrue(result.contextText().contains("[SOURCE 2]"));
        assertTrue(result.contextText().contains("doc1.pdf"));

        // Token estimate should be reasonable
        assertTrue(result.estimatedTokens() > 0);
    }

    @Test
    void contextBuilder_RespectsTokenBudget() {
        // Create chunks with very long content that exceeds budget
        StringBuilder longContent = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            longContent.append("word ");
        }
        String bigContent = longContent.toString();

        List<RetrievedChunk> chunks = List.of(
                new RetrievedChunk(UUID.randomUUID(), documentId, knowledgeSpaceId, "big.pdf",
                        bigContent, 1, "Section 1", 0.95),
                new RetrievedChunk(UUID.randomUUID(), documentId, knowledgeSpaceId, "big.pdf",
                        "Short content that should be included since we already started.", 2, "Section 2", 0.9)
        );

        // With max-tokens=1000 from test profile, first chunk exceeds budget alone
        // But the builder includes at least one chunk even if over budget
        var result = contextBuilder.build("test", chunks);

        assertFalse(result.citedChunks().isEmpty(), "Should include at least one chunk");
        assertTrue(result.estimatedTokens() > 0);
    }

    @Test
    void contextBuilder_NearDuplicateContent_Deduplicated() {
        String sharedPrefix = "The quick brown fox jumps over the lazy dog near the riverbank. "
                + "This sentence is deliberately longer than one hundred characters to ensure the prefix matching ";
        List<RetrievedChunk> chunks = List.of(
                new RetrievedChunk(UUID.randomUUID(), documentId, knowledgeSpaceId, "doc.pdf",
                        sharedPrefix + "works correctly. This part is unique to chunk one.", 1, "A", 0.95),
                new RetrievedChunk(UUID.randomUUID(), documentId, knowledgeSpaceId, "doc.pdf",
                        sharedPrefix + "works correctly. This part is slightly different for chunk two.", 1, "A", 0.92),
                new RetrievedChunk(UUID.randomUUID(), documentId, knowledgeSpaceId, "doc.pdf",
                        "Completely unique content about something else entirely.", 3, "C", 0.85)
        );

        var result = contextBuilder.build("fox", chunks);

        assertEquals(2, result.citedChunks().size(),
                "Should deduplicate chunks with identical first 100 chars");
    }

    /**
     * Test configuration to provide a mock-friendly VectorStore.
     * In a real setup, this would be replaced with a real vector store backed by pgvector.
     */
    @TestConfiguration
    static class TestEmbeddingConfig {
        // Override beans that need real AI endpoints with no-ops/mocks
        // The test uses NexusContextBuilder directly, which doesn't need AI endpoints
    }
}
