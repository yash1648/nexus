package com.nexus.conversation.repository;

import com.nexus.conversation.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    List<Conversation> findByKnowledgeSpaceIdOrderByUpdatedAtDesc(UUID knowledgeSpaceId);
}