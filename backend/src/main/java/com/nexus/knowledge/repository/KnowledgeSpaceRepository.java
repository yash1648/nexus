package com.nexus.knowledge.repository;

import com.nexus.knowledge.entity.KnowledgeSpace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface KnowledgeSpaceRepository extends JpaRepository<KnowledgeSpace, UUID> {

    List<KnowledgeSpace> findByWorkspaceIdOrderByUpdatedAtDesc(UUID workspaceId);
}
