package com.nexus.ai.rag.retrieval;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Retrieves relevant chunks from the vector store with knowledge-space isolation.
 */
@Service
public class NexusRetriever {

    private final VectorStore vectorStore;

    @Value("${nexus.rag.candidate-count:24}")
    private int candidateCount;

    public NexusRetriever(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Retrieve top-k chunks for a query within a specific knowledge space.
     * Optionally filters by selected document IDs.
     */
    public List<RetrievedChunk> retrieve(UUID knowledgeSpaceId, String query, List<UUID> documentIds) {
        StringBuilder filterExpr = new StringBuilder();
        filterExpr.append("knowledgeSpaceId == '").append(knowledgeSpaceId).append("'");

        if (documentIds != null && !documentIds.isEmpty()) {
            filterExpr.append(" && documentId in [");
            for (int i = 0; i < documentIds.size(); i++) {
                if (i > 0) filterExpr.append(", ");
                filterExpr.append("'").append(documentIds.get(i)).append("'");
            }
            filterExpr.append("]");
        }

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(candidateCount)
                .similarityThreshold(0.0)
                .filterExpression(filterExpr.toString())
                .build();

        List<Document> results = vectorStore.similaritySearch(request);

        return results.stream()
                .map(this::toRetrievedChunk)
                .toList();
    }

    private RetrievedChunk toRetrievedChunk(Document doc) {
        var meta = doc.getMetadata();
        return new RetrievedChunk(
                UUID.fromString((String) meta.get("chunkId")),
                UUID.fromString((String) meta.get("documentId")),
                UUID.fromString((String) meta.get("knowledgeSpaceId")),
                (String) meta.get("filename"),
                doc.getText(),
                meta.get("pageNumber") != null ? ((Number) meta.get("pageNumber")).intValue() : 0,
                (String) meta.get("sectionTitle"),
                doc.getScore()
        );
    }
}