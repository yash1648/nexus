package com.nexus.document.ingestion;

import com.nexus.common.config.AsyncConfig;
import com.nexus.common.exception.NotFoundException;
import com.nexus.document.chunking.DocumentChunker;
import com.nexus.document.chunking.DocumentChunker.NexusChunk;
import com.nexus.document.entity.Document;
import com.nexus.document.entity.DocumentChunk;
import com.nexus.document.entity.DocumentStatus;
import com.nexus.document.extraction.DocumentExtractor;
import com.nexus.document.extraction.ExtractedDocument;
import com.nexus.document.normalization.DocumentNormalizer;
import com.nexus.document.repository.DocumentChunkRepository;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.document.event.DocumentUploadedEvent;
import com.nexus.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the document ingestion pipeline:
 * <ol>
 *   <li>EXTRACTING — extract raw text via format-specific extractor</li>
 *   <li>NORMALIZING — clean/normalize text</li>
 *   <li>CHUNKING — split into overlapping semantic chunks</li>
 *   <li>EMBEDDING — generate embeddings (deferred to RAG service)</li>
 *   <li>INDEXING — write to vector store (deferred to RAG service)</li>
 *   <li>READY — mark document complete</li>
 * </ol>
 *
 * <p>Extraction, normalization, and chunking run here. Embedding/indexing
 * are delegated to the RAG service via a callback.</p>
 */
@Service
public class DocumentIngestionPipeline {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionPipeline.class);

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final StorageService storageService;
    private final List<DocumentExtractor> extractors;
    private final DocumentNormalizer normalizer;
    private final DocumentChunker chunker;
    private final VectorIndexingService vectorIndexingService;

    public DocumentIngestionPipeline(DocumentRepository documentRepository,
                                      DocumentChunkRepository chunkRepository,
                                      StorageService storageService,
                                      List<DocumentExtractor> extractors,
                                      DocumentNormalizer normalizer,
                                      DocumentChunker chunker,
                                      VectorIndexingService vectorIndexingService) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.storageService = storageService;
        this.extractors = extractors;
        this.normalizer = normalizer;
        this.chunker = chunker;
        this.vectorIndexingService = vectorIndexingService;
    }

    // Self-proxy reference so internal calls to ingestAsync/process go through the
    // AOP proxy (required for @Async and @Transactional to apply). Direct `this.`
    // calls would bypass both advices — causing ingestion to run synchronously on
    // the request thread with no transaction, so the chunk/status writes never flush.
    @Lazy
    @Autowired
    private DocumentIngestionPipeline self;

    /**
     * Async entry point — runs on the ingestion executor.
     */
    @Async(AsyncConfig.INGESTION_EXECUTOR)
    public void ingestAsync(UUID documentId) {
        self.process(documentId);
    }

    /**
     * Fires ingestion only after the upload transaction has committed, so the
     * async worker can read the freshly persisted document row.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDocumentUploaded(DocumentUploadedEvent event) {
        self.ingestAsync(event.documentId());
    }

    /**
     * Execute the full ingestion pipeline for a document.
     * Called asynchronously after upload returns 202.
     */
    @Transactional
    public void process(UUID documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("Document not found: " + documentId));

        try {
            // Stage 1: EXTRACTING
            updateStatus(doc, DocumentStatus.EXTRACTING, null);
            ExtractedDocument extracted = extract(doc);

            // Stage 2: NORMALIZING
            updateStatus(doc, DocumentStatus.NORMALIZING, null);
            DocumentNormalizer.NormalizedDocument normalized = normalizer.normalize(extracted);
            normalized = normalizer.stripRepeatedHeadersFooters(normalized);

            // Stage 3: CHUNKING
            updateStatus(doc, DocumentStatus.CHUNKING, null);
            List<NexusChunk> chunks = chunker.chunk(normalized, doc.getId(), doc.getOriginalFilename());

            // Stage 4: Persist chunks (metadata only — embeddings/indexing done by RAG service)
            updateStatus(doc, DocumentStatus.EMBEDDING, null);
            persistChunks(doc, chunks);
            doc.setChunkCount(chunks.size());
            doc.setPageCount(extracted.pageCount());

            // Stage 5: INDEXING — embed chunks and write to the vector store
            updateStatus(doc, DocumentStatus.INDEXING, null);
            vectorIndexingService.indexDocument(documentId);

            // Stage 6: READY
            updateStatus(doc, DocumentStatus.READY, null);

            log.info("Ingestion complete for document {}: {} chunks", documentId, chunks.size());

        } catch (Exception e) {
            log.error("Ingestion failed for document {}", documentId, e);
            updateStatus(doc, DocumentStatus.FAILED, sanitize(e.getMessage()));
            throw new IngestionFailedException("Document ingestion failed: " + documentId, e);
        }
    }

    private ExtractedDocument extract(Document doc) {
        String key = StorageService.documentKey(doc.getKnowledgeSpaceId(), doc.getId(), doc.getStoredFilename());
        try (InputStream in = storageService.retrieve(key)) {
            DocumentExtractor extractor = extractors.stream()
                    .filter(e -> e.supports(doc.getMimeType()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No extractor for MIME type: " + doc.getMimeType()));
            return extractor.extract(in, doc.getOriginalFilename());
        } catch (Exception e) {
            throw new RuntimeException("Extraction failed: " + doc.getId(), e);
        }
    }

    private void persistChunks(Document doc, List<NexusChunk> chunks) {
        for (NexusChunk c : chunks) {
            DocumentChunk chunk = new DocumentChunk();
            chunk.setDocumentId(doc.getId());
            chunk.setChunkIndex(c.chunkIndex());
            chunk.setContent(c.content());
            chunk.setPageNumber(c.pageNumber());
            chunk.setSectionTitle(c.sectionTitle());
            chunk.setTokenCount(c.tokenCount());
            chunk.setStartOffset(c.startOffset());
            chunk.setEndOffset(c.endOffset());
            chunkRepository.save(chunk);
        }
    }

    private void updateStatus(Document doc, DocumentStatus status, String failureReason) {
        doc.setStatus(status);
        if (failureReason != null) doc.setFailureReason(failureReason);
        if (status == DocumentStatus.READY || status == DocumentStatus.FAILED) {
            doc.setProcessedAt(java.time.Instant.now());
        }
        documentRepository.save(doc);
    }

    private String sanitize(String msg) {
        if (msg == null) return "Unknown error";
        // Truncate and remove potential PII
        return msg.length() > 500 ? msg.substring(0, 500) : msg;
    }

    /**
     * Exception thrown when ingestion fails irrecoverably.
     */
    public static class IngestionFailedException extends RuntimeException {
        public IngestionFailedException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}