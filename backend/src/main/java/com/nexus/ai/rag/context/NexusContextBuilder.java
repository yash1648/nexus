package com.nexus.ai.rag.context;

import com.nexus.ai.rag.retrieval.RetrievedChunk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Builds a context window from reranked chunks for the LLM.
 * Assigns citation numbers, removes near-duplicates, respects token budget.
 */
@Component
public class NexusContextBuilder {

    @Value("${nexus.rag.context-max-tokens:3500}")
    private int maxTokens;

    @Value("${nexus.rag.final-context-chunks:8}")
    private int maxChunks;

    /**
     * Build context from reranked chunks.
     */
    public ContextResult build(String query, List<RetrievedChunk> chunks) {
        // Remove near-duplicates
        List<RetrievedChunk> deduped = deduplicate(chunks);

        // Take top chunks within budget
        List<CitedChunk> cited = new ArrayList<>();
        int tokenSum = 0;

        for (int i = 0; i < Math.min(deduped.size(), maxChunks); i++) {
            RetrievedChunk chunk = deduped.get(i);
            int tokens = estimateTokens(chunk.content());

            if (tokenSum + tokens > maxTokens && !cited.isEmpty()) break;

            cited.add(new CitedChunk(
                    i + 1, // citation number
                    chunk.chunkId(),
                    chunk.documentId(),
                    chunk.filename(),
                    chunk.content(),
                    chunk.pageNumber(),
                    chunk.sectionTitle(),
                    chunk.score()
            ));
            tokenSum += tokens;
        }

        // Build context string
        StringBuilder context = new StringBuilder();
        for (CitedChunk c : cited) {
            context.append("[SOURCE ").append(c.citationNumber()).append("]\n");
            context.append("Document: ").append(c.filename()).append("\n");
            if (c.sectionTitle() != null && !c.sectionTitle().isBlank()) {
                context.append("Section: ").append(c.sectionTitle()).append("\n");
            }
            if (c.pageNumber() > 0) {
                context.append("Page: ").append(c.pageNumber()).append("\n");
            }
            context.append("\n").append(c.content()).append("\n\n");
        }

        return new ContextResult(context.toString().strip(), cited, tokenSum);
    }

    /**
     * Remove near-duplicate chunks based on content similarity.
     */
    private List<RetrievedChunk> deduplicate(List<RetrievedChunk> chunks) {
        List<RetrievedChunk> result = new ArrayList<>();
        Set<String> seenHashes = new HashSet<>();

        for (RetrievedChunk c : chunks) {
            // Simple hash of first 100 chars for deduplication
            String prefix = c.content().length() > 100
                    ? c.content().substring(0, 100)
                    : c.content();
            String hash = Integer.toHexString(prefix.hashCode());

            if (seenHashes.add(hash)) {
                result.add(c);
            }
        }
        return result;
    }

    private int estimateTokens(String text) {
        return Math.max(1, text.length() / 4);
    }

    /**
     * Context build result with cited chunks.
     */
    public record ContextResult(
            String contextText,
            List<CitedChunk> citedChunks,
            int estimatedTokens
    ) {}

    /**
     * A chunk with an assigned citation number.
     */
    public record CitedChunk(
            int citationNumber,
            UUID chunkId,
            UUID documentId,
            String filename,
            String content,
            int pageNumber,
            String sectionTitle,
            Double score
    ) {}
}