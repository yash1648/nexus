package com.nexus.ai.rag.retrieval;

import java.util.List;
import java.util.UUID;

/**
 * A chunk retrieved from the vector store with metadata for citation and display.
 */
public record RetrievedChunk(
        UUID chunkId,
        UUID documentId,
        UUID knowledgeSpaceId,
        String filename,
        String content,
        int pageNumber,
        String sectionTitle,
        Double score
) {}