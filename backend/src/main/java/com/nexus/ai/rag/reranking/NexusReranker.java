package com.nexus.ai.rag.reranking;

import com.nexus.ai.rag.retrieval.RetrievedChunk;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reranks retrieved chunks using a composite scoring function.
 * <p>
 * Score = vectorScore * 0.60 + keywordScore * 0.15 + entityScore * 0.15 + headingScore * 0.10
 */
@Component
public class NexusReranker {

    /**
     * Rerank chunks by combined relevance score.
     */
    public List<RetrievedChunk> rerank(String query, List<RetrievedChunk> candidates) {
        if (candidates.isEmpty()) return List.of();

        // Extract query terms
        Set<String> queryTerms = extractTerms(query.toLowerCase());
        Set<String> queryEntities = extractEntities(query);

        // Score each candidate
        List<ScoredChunk> scored = candidates.stream()
                .map(c -> new ScoredChunk(c, score(queryTerms, queryEntities, c)))
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .toList();

        // Limit and apply diversity
        return scored.stream()
                .map(ScoredChunk::chunk)
                .limit(20)
                .collect(Collectors.toList());
    }

    private double score(Set<String> queryTerms, Set<String> queryEntities, RetrievedChunk chunk) {
        String content = chunk.content().toLowerCase();
        String filename = chunk.filename().toLowerCase();
        String section = chunk.sectionTitle() != null ? chunk.sectionTitle().toLowerCase() : "";

        // Vector similarity (already in chunk.score())
        double vectorScore = chunk.score() != null ? chunk.score() : 0.0;

        // Keyword overlap
        int keywordMatches = (int) queryTerms.stream()
                .filter(t -> content.contains(t) || filename.contains(t) || section.contains(t))
                .count();
        double keywordScore = Math.min(1.0, keywordMatches / (double) Math.max(1, queryTerms.size()));

        // Entity match
        int entityMatches = (int) queryEntities.stream()
                .filter(e -> content.contains(e.toLowerCase()))
                .count();
        double entityScore = queryEntities.isEmpty() ? 0.5 : Math.min(1.0, entityMatches / (double) queryEntities.size());

        // Heading relevance
        double headingScore = 0.0;
        if (!section.isBlank() && queryTerms.stream().anyMatch(section::contains)) {
            headingScore = 1.0;
        }

        // Composite score
        return vectorScore * 0.60
                + keywordScore * 0.15
                + entityScore * 0.15
                + headingScore * 0.10;
    }

    private Set<String> extractTerms(String text) {
        return java.util.Arrays.stream(text.split("\\W+"))
                .filter(s -> s.length() > 2)
                .collect(Collectors.toSet());
    }

    private Set<String> extractEntities(String text) {
        // Simple heuristic: capitalized words/phrases
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("\\b[A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*\\b");
        java.util.regex.Matcher m = p.matcher(text);
        java.util.Set<String> entities = new java.util.HashSet<>();
        while (m.find()) {
            entities.add(m.group());
        }
        return entities;
    }

    private record ScoredChunk(RetrievedChunk chunk, double score) {}
}