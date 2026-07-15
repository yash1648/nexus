package com.nexus.document.repository;

import com.nexus.document.entity.Document;
import com.nexus.document.entity.DocumentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByKnowledgeSpaceIdOrderByUploadedAtDesc(UUID knowledgeSpaceId);

    Optional<Document> findByKnowledgeSpaceIdAndChecksum(UUID knowledgeSpaceId, String checksum);

    long countByKnowledgeSpaceIdAndStatus(UUID knowledgeSpaceId, DocumentStatus status);

    long countByKnowledgeSpaceId(UUID knowledgeSpaceId);
}
