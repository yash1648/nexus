package com.nexus.document.service;

import com.nexus.common.config.AsyncConfig;
import com.nexus.common.exception.BadRequestException;
import com.nexus.common.exception.ConflictException;
import com.nexus.common.exception.NotFoundException;
import com.nexus.document.dto.DocumentDtos;
import com.nexus.document.entity.Document;
import com.nexus.document.entity.DocumentStatus;
import com.nexus.document.ingestion.DocumentIngestionPipeline;
import com.nexus.document.repository.DocumentRepository;
import com.nexus.knowledge.service.KnowledgeSpaceService;
import com.nexus.document.event.DocumentUploadedEvent;
import com.nexus.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Document upload, lifecycle, and query service.
 *
 * <p>Upload flow:
 * <ol>
 *   <li>Validate file type and size</li>
 *   <li>Compute SHA-256 checksum</li>
 *   <li>Detect duplicate within same knowledge space</li>
 *   <li>Persist Document record</li>
 *   <li>Store original file via StorageService</li>
 *   <li>Return 202 Accepted — background ingestion follows</li>
 * </ol>
 */
@Service
@Transactional(readOnly = true)
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private static final List<String> ALLOWED_MIME_TYPES = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain",
            "text/markdown",
            "text/x-markdown",
            "application/octet-stream"  // fallback for .md/.txt uploads
    );

    private final DocumentRepository documentRepository;
    private final KnowledgeSpaceService spaceService;
    private final StorageService storageService;
    private final DocumentIngestionPipeline ingestionPipeline;
    private final ApplicationEventPublisher eventPublisher;

    public DocumentService(DocumentRepository documentRepository,
                           KnowledgeSpaceService spaceService,
                           StorageService storageService,
                           DocumentIngestionPipeline ingestionPipeline,
                           ApplicationEventPublisher eventPublisher) {
        this.documentRepository = documentRepository;
        this.spaceService = spaceService;
        this.storageService = storageService;
        this.ingestionPipeline = ingestionPipeline;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Document upload(UUID knowledgeSpaceId, MultipartFile file) {
        spaceService.getOwned(knowledgeSpaceId); // authorization

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String mimeType = file.getContentType();

        if (mimeType == null || !isSupported(mimeType)) {
            throw new BadRequestException("unsupported file type: " + mimeType);
        }

        String storedFilename = UUID.randomUUID() + extensionFrom(originalFilename);
        String checksum;
        try {
            checksum = sha256(file.getInputStream());
        } catch (IOException e) {
            throw new BadRequestException("cannot read uploaded file");
        }

        // Duplicate detection within same space
        documentRepository.findByKnowledgeSpaceIdAndChecksum(knowledgeSpaceId, checksum)
                .ifPresent(existing -> {
                    throw new ConflictException("a file with identical content already exists in this knowledge space");
                });

        String storageKey = StorageService.documentKey(knowledgeSpaceId, UUID.randomUUID(), storedFilename);
        try {
            storageService.store(storageKey, file.getInputStream(), file.getSize());
        } catch (IOException e) {
            throw new RuntimeException("failed to store uploaded file", e);
        }

        Document doc = new Document();
        doc.setKnowledgeSpaceId(knowledgeSpaceId);
        doc.setOriginalFilename(originalFilename);
        doc.setStoredFilename(storedFilename);
        doc.setMimeType(mimeType);
        doc.setFileSize(file.getSize());
        doc.setChecksum(checksum);
        doc.setStatus(DocumentStatus.UPLOADED);
        // uploadedAt / createdAt are set by DB defaults
        doc = documentRepository.save(doc);

        // Update storage key with actual document id
        String finalKey = StorageService.documentKey(knowledgeSpaceId, doc.getId(), storedFilename);
        // The temp key has wrong doc id — rewrite
        storageService.store(finalKey, storageService.retrieve(storageKey), file.getSize());
        storageService.delete(storageKey);
        doc.setStoredFilename(storedFilename); // already correct

        log.info("Uploaded document {} ({}, {} bytes) to space {}",
                doc.getId(), originalFilename, file.getSize(), knowledgeSpaceId);

        eventPublisher.publishEvent(new DocumentUploadedEvent(doc.getId()));

        return doc;
    }

    public List<Document> listBySpace(UUID knowledgeSpaceId) {
        spaceService.getAccessible(knowledgeSpaceId);
        return documentRepository.findByKnowledgeSpaceIdOrderByUploadedAtDesc(knowledgeSpaceId);
    }

    public Document getAccessible(UUID documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("document not found"));
        spaceService.getAccessible(doc.getKnowledgeSpaceId());
        return doc;
    }

    public Document getOwned(UUID documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("document not found"));
        spaceService.getOwned(doc.getKnowledgeSpaceId());
        return doc;
    }

    @Transactional
    public void updateStatus(UUID documentId, DocumentStatus status, String failureReason) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("document not found"));
        doc.setStatus(status);
        if (failureReason != null) {
            doc.setFailureReason(failureReason);
        }
        if (status == DocumentStatus.READY || status == DocumentStatus.FAILED) {
            doc.setProcessedAt(java.time.Instant.now());
        }
        documentRepository.save(doc);
    }

    @Transactional
    public void delete(UUID documentId) {
        Document doc = getOwned(documentId);
        String key = StorageService.documentKey(doc.getKnowledgeSpaceId(), doc.getId(), doc.getStoredFilename());
        storageService.delete(key);
        documentRepository.delete(doc);
        log.info("Deleted document {}", documentId);
    }

    // --- helpers ---

    private boolean isSupported(String mimeType) {
        return ALLOWED_MIME_TYPES.contains(mimeType);
    }

    private static String sha256(InputStream data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int read;
            while ((read = data.read(buf)) != -1) {
                md.update(buf, 0, read);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 computation failed", e);
        }
    }

    private static String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) return "unnamed";
        // Strip path traversal attempts
        name = name.replaceAll("[/\\\\]", "_");
        // Limit length
        if (name.length() > 256) {
            String ext = extensionFrom(name);
            name = name.substring(0, 240) + ext;
        }
        return name;
    }

    private static String extensionFrom(String filename) {
        int dot = filename.lastIndexOf('.');
        return (dot > 0) ? filename.substring(dot) : "";
    }
}
