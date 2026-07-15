package com.nexus.ai.rag.citation;

import com.nexus.ai.rag.context.NexusContextBuilder;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates model-generated citations against the provided context sources.
 */
@Component
public class NexusCitationValidator {

    // ponytail: model emits non-deterministic markers — [1], [SOURCE 1], [SOURCE<U+202F>1],
    // and fullwidth 【SOURCE 1】 (U+3010/U+3011). One tolerant regex + normalization covers all.
    private static final Pattern CITATION_PATTERN = Pattern.compile("\\[(?:\\w+\\p{IsWhiteSpace}*)?(\\d+)\\]");

    // ponytail: fold fullwidth brackets + unicode spaces to ASCII so the marker regex matches LLM output
    public static String normalize(String answer) {
        if (answer == null) return answer;
        return answer
                .replace('【', '[').replace('】', ']')   // fullwidth brackets
                .replace('〔', '[').replace('〕', ']')
                .replace('〖', '[').replace('〗', ']')
                .replace('（', '(').replace('）', ')')   // fullwidth parens
                .replace('\u202f', ' ').replace('\u00a0', ' '); // narrow no-break / nbsp
    }

    /**
     * Validate citations in the model's answer.
     */
    public ValidationResult validate(String answer, List<NexusContextBuilder.CitedChunk> sources) {
        Map<Integer, NexusContextBuilder.CitedChunk> sourceMap = new HashMap<>();
        for (NexusContextBuilder.CitedChunk s : sources) {
            sourceMap.put(s.citationNumber(), s);
        }

        List<ValidCitation> valid = new ArrayList<>();
        List<InvalidCitation> invalid = new ArrayList<>();

        Matcher m = CITATION_PATTERN.matcher(normalize(answer));
        while (m.find()) {
            int num = Integer.parseInt(m.group(1));
            NexusContextBuilder.CitedChunk source = sourceMap.get(num);
            if (source != null) {
                valid.add(new ValidCitation(
                        num,
                        source.chunkId(),
                        source.documentId(),
                        source.filename(),
                        source.pageNumber(),
                        source.sectionTitle(),
                        source.content().substring(0, Math.min(200, source.content().length()))
                ));
            } else {
                invalid.add(new InvalidCitation(num, "No source with number " + num + " in context"));
            }
        }

        return new ValidationResult(valid, invalid);
    }

    public record ValidCitation(
            int number,
            UUID chunkId,
            UUID documentId,
            String documentName,
            int pageNumber,
            String sectionTitle,
            String quote
    ) {}

    public record InvalidCitation(int number, String reason) {}

    public record ValidationResult(
            List<ValidCitation> validCitations,
            List<InvalidCitation> invalidCitations
    ) {}
}