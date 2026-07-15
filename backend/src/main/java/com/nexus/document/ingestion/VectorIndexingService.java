package com.nexus.document.ingestion;

import com.nexus.document.entity.Document;
import com.nexus.document.entity.DocumentChunk;
import com.nexus.document.repository.DocumentChunkRepository;
import com.nexus.document.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Indexes document chunks into the vector store after ingestion.
 * Called after DocumentIngestionPipeline completes the local DB persistence.
 */
@Service
public class VectorIndexingService {

    private static final Logger log = LoggerFactory.getLogger(VectorIndexingService.class);

    private final VectorStore vectorStore;
    private final DocumentChunkRepository chunkRepository;
    private final DocumentRepository documentRepository;

    public VectorIndexingService(VectorStore vectorStore,
                                  DocumentChunkRepository chunkRepository,
                                  DocumentRepository documentRepository) {
        this.vectorStore = vectorStore;
        this.chunkRepository = chunkRepository;
        this.documentRepository = documentRepository;
    }

    /**
     * Index all chunks for a document into the vector store.
     */
    @Transactional
    public void indexDocument(UUID documentId) {
        com.nexus.document.entity.Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));

        List<DocumentChunk> chunks = chunkRepository.findByDocumentIdOrderByChunkIndex(documentId);
        if (chunks.isEmpty()) {
            log.warn("No chunks to index for document {}", documentId);
            return;
        }

        List<org.springframework.ai.document.Document> aiDocuments = chunks.stream()
                .map(c -> toAiDocument(c, doc))
                .collect(Collectors.toList());

        vectorStore.add(aiDocuments);
        log.info("Indexed {} chunks for document {} into vector store", chunks.size(), documentId);
    }

    /**
     * Re-index a document (delete old, add new). Used for retry.
     */
    @Transactional
    public void reindexDocument(UUID documentId) {
        com.nexus.document.entity.Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));

        // Delete existing vectors for this document
        chunkRepository.findByDocumentIdOrderByChunkIndex(documentId).forEach(chunk -> {
            vectorStore.delete(List.of(chunk.getId().toString()));
        });

        // Re-index
        indexDocument(documentId);
    }

    private org.springframework.ai.document.Document toAiDocument(DocumentChunk chunk, com.nexus.document.entity.Document doc) {
        var metadata = new java.util.HashMap<String, Object>();
        metadata.put("chunkId", chunk.getId().toString());
        metadata.put("documentId", chunk.getDocumentId().toString());
        metadata.put("knowledgeSpaceId", doc.getKnowledgeSpaceId().toString());
        // Spring AI metadata rejects null values; chunk fields are nullable.
        if (doc.getOriginalFilename() != null) metadata.put("filename", doc.getOriginalFilename());
        if (chunk.getPageNumber() != null) metadata.put("pageNumber", chunk.getPageNumber());
        if (chunk.getSectionTitle() != null) metadata.put("sectionTitle", chunk.getSectionTitle());
        if (chunk.getTokenCount() != null) metadata.put("tokenCount", chunk.getTokenCount());

        return new org.springframework.ai.document.Document(chunk.getContent(), metadata);
    }
}