package com.nexus.ai.rag.query;

import com.nexus.ai.rag.NexusRagService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewrites conversational queries into retrieval-optimized queries.
 * Uses conversation history to resolve references and expand context.
 */
@Component
public class NexusQueryRewriter {

    private static final Pattern PRONOUN_PATTERN = Pattern.compile(
            "(?i)\\b(it|they|them|this|that|these|those|he|she|his|her|their)\\b");
    private static final Pattern REFERENCE_PATTERN = Pattern.compile(
            "(?i)\\b(the (?:former|latter|above|below|previous|next)|(?:aforementioned|mentioned|said|referenced))\\b");

    /**
     * Rewrite a query using conversation history for context.
     */
    public String rewrite(String query, List<NexusRagService.ConversationMessage> history) {
        if (history == null || history.isEmpty()) return query;

        // Get last few user/assistant exchanges for context
        String context = history.stream()
                .filter(m -> "user".equals(m.role()) || "assistant".equals(m.role()))
                .map(m -> m.role() + ": " + m.content())
                .limit(6)
                .reduce((a, b) -> a + "\n" + b)
                .orElse("");

        if (context.isBlank()) return query;

        // Check if query has unresolved references
        if (hasUnresolvedReferences(query)) {
            return expandWithContext(query, context);
        }

        return query;
    }

    private boolean hasUnresolvedReferences(String query) {
        return PRONOUN_PATTERN.matcher(query).find() || REFERENCE_PATTERN.matcher(query).find();
    }

    private String expandWithContext(String query, String context) {
        // Simple heuristic: prepend context summary
        // A more sophisticated version would use an LLM to rewrite
        String summary = context.length() > 500 ? context.substring(0, 500) + "..." : context;
        return "Context: " + summary + "\n\nRewritten query: " + query;
    }

    /**
     * Generate multiple query variations for multi-query retrieval.
     */
    public List<String> multiQuery(String query, NexusQueryAnalyzer.AnalysisResult analysis) {
        List<String> queries = new java.util.ArrayList<>();
        queries.add(query); // original

        // Add entity-focused variants
        for (String entity : analysis.entities()) {
            queries.add(entity + " " + query);
        }

        // Add keyword-focused variants for comparison/reasoning
        if (analysis.requiresComparison() || analysis.intent() == NexusQueryAnalyzer.QueryIntent.REASONING) {
            queries.add("comparison " + query);
            queries.add("versus " + query);
        }

        return queries.stream().distinct().limit(5).toList();
    }
}