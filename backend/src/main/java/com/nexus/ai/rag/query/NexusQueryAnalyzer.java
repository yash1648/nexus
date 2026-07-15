package com.nexus.ai.rag.query;

import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes a user query to determine intent and characteristics.
 * Uses deterministic rules with optional LLM enhancement.
 */
@Component
public class NexusQueryAnalyzer {

    private static final Pattern COMPARISON_PATTERN = Pattern.compile(
            "(?i)\\b(versus|vs\\.?|compare|difference|better|worse|prefer|choose|select|over|instead|rather than)\\b");
    private static final Pattern SUMMARY_PATTERN = Pattern.compile(
            "(?i)\\b(summarize|summary|tldr|overview|brief|gist|key points|main points)\\b");
    private static final Pattern EXPLANATION_PATTERN = Pattern.compile(
            "(?i)\\b(why|how|explain|reason|cause|because|mechanism|work|function)\\b");
    private static final Pattern FACTUAL_PATTERN = Pattern.compile(
            "(?i)\\b(what|who|when|where|which|is|are|was|were|define|definition|meaning)\\b");
    private static final Pattern REASONING_PATTERN = Pattern.compile(
            "(?i)\\b(analyze|evaluate|assess|critique|implication|consequence|impact|effect|result)\\b");
    private static final Pattern TIMELINE_PATTERN = Pattern.compile(
            "(?i)\\b(timeline|history|evolution|chronology|sequence|order|when did|over time)\\b");
    private static final Pattern LIST_PATTERN = Pattern.compile(
            "(?i)\\b(list|enumerate|all|every|names|types|kinds|categories|examples)\\b");

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for",
            "of", "with", "by", "from", "about", "into", "through", "during",
            "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
            "do", "does", "did", "will", "would", "could", "should", "may", "might",
            "can", "must", "shall", "what", "which", "who", "whom", "whose", "where",
            "when", "why", "how", "this", "that", "these", "those", "it", "its"
    );

    /**
     * Query intent categories.
     */
    public enum QueryIntent {
        FACTUAL, EXPLANATION, COMPARISON, SUMMARY, REASONING, TIMELINE, LIST, UNKNOWN
    }

    /**
     * Analysis result.
     */
    public record AnalysisResult(
            QueryIntent intent,
            List<String> entities,
            boolean requiresComparison,
            boolean requiresMultipleSources,
            List<String> keywords
    ) {}

    public AnalysisResult analyze(String query) {
        QueryIntent intent = detectIntent(query);
        List<String> entities = extractEntities(query);
        List<String> keywords = extractKeywords(query);

        boolean requiresComparison = intent == QueryIntent.COMPARISON;
        boolean requiresMultipleSources = requiresComparison ||
                intent == QueryIntent.REASONING ||
                intent == QueryIntent.TIMELINE;

        return new AnalysisResult(intent, entities, requiresComparison, requiresMultipleSources, keywords);
    }

    private QueryIntent detectIntent(String query) {
        if (COMPARISON_PATTERN.matcher(query).find()) return QueryIntent.COMPARISON;
        if (SUMMARY_PATTERN.matcher(query).find()) return QueryIntent.SUMMARY;
        if (EXPLANATION_PATTERN.matcher(query).find()) return QueryIntent.EXPLANATION;
        if (REASONING_PATTERN.matcher(query).find()) return QueryIntent.REASONING;
        if (TIMELINE_PATTERN.matcher(query).find()) return QueryIntent.TIMELINE;
        if (LIST_PATTERN.matcher(query).find()) return QueryIntent.LIST;
        if (FACTUAL_PATTERN.matcher(query).find()) return QueryIntent.FACTUAL;
        return QueryIntent.UNKNOWN;
    }

    private List<String> extractEntities(String query) {
        // Simple heuristic: capitalized words/phrases that aren't stop words
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b[A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*\\b").matcher(query);
        java.util.List<String> result = new java.util.ArrayList<>();
        while (m.find()) {
            String w = m.group();
            if (!STOP_WORDS.contains(w.toLowerCase())) {
                result.add(w);
            }
        }
        return result.stream().distinct().toList();
    }

    private List<String> extractKeywords(String query) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b\\w+\\b")
                .matcher(query.toLowerCase());
        java.util.List<String> result = new java.util.ArrayList<>();
        while (m.find()) {
            String w = m.group();
            if (w.length() > 2 && !STOP_WORDS.contains(w)) {
                result.add(w);
            }
        }
        return result.stream().distinct().toList();
    }
}