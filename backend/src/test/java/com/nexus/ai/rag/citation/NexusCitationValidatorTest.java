package com.nexus.ai.rag.citation;

import com.nexus.ai.rag.context.NexusContextBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NexusCitationValidatorTest {

    private NexusCitationValidator validator;

    @BeforeEach
    void setUp() {
        validator = new NexusCitationValidator();
    }

    @Test
    void validate_NoCitations_ReturnsEmptyResults() {
        String answer = "This answer has no citations at all.";
        List<NexusContextBuilder.CitedChunk> sources = List.of();

        NexusCitationValidator.ValidationResult result = validator.validate(answer, sources);

        assertTrue(result.validCitations().isEmpty());
        assertTrue(result.invalidCitations().isEmpty());
    }

    @Test
    void validate_ValidCitation_ReturnsValidResult() {
        String answer = "According to the documentation [SOURCE 1], this is correct.";
        UUID chunkId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        var source = new NexusContextBuilder.CitedChunk(
                1, chunkId, docId, "doc.pdf",
                "The documentation says this is correct.", 1, "Introduction", 0.95
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(1, result.validCitations().size());
        assertEquals(0, result.invalidCitations().size());
        assertEquals(1, result.validCitations().get(0).number());
        assertEquals("doc.pdf", result.validCitations().get(0).documentName());
    }

    @Test
    void validate_InvalidCitationNumber_ReturnsInvalid() {
        String answer = "As shown in [SOURCE 5], this is proven.";
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.pdf",
                "Content", 1, "Intro", 0.9
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertTrue(result.validCitations().isEmpty());
        assertEquals(1, result.invalidCitations().size());
        assertEquals(5, result.invalidCitations().get(0).number());
        assertTrue(result.invalidCitations().get(0).reason().contains("No source with number 5"));
    }

    @Test
    void validate_MultipleCitations_SomeValidSomeInvalid() {
        String answer = "From [SOURCE 1] and [SOURCE 3], we can conclude.";
        var source1 = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc1.pdf",
                "Content 1", 1, "Intro", 0.9
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source1));

        assertEquals(1, result.validCitations().size());
        assertEquals(1, result.invalidCitations().size());
        assertEquals(3, result.invalidCitations().get(0).number());
    }

    @Test
    void validate_MultipleReferencesToSameSource_AllResolved() {
        String answer = "First [SOURCE 1] and then again [SOURCE 1].";
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.pdf",
                "Content", 1, "Intro", 0.9
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(2, result.validCitations().size(),
                "Both references to source 1 should be valid");
        assertTrue(result.invalidCitations().isEmpty());
    }

    @Test
    void validate_MixedValidAndInvalid_ReturnsMixed() {
        String answer = "Claims from [SOURCE 1] and [SOURCE 99] are supported.";
        var source1 = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.pdf",
                "Content", 1, "Intro", 0.9
        );
        var source2 = new NexusContextBuilder.CitedChunk(
                2, UUID.randomUUID(), UUID.randomUUID(), "other.pdf",
                "Other content", 2, "Methods", 0.85
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source1, source2));

        assertEquals(1, result.validCitations().size());
        assertEquals(1, result.invalidCitations().size());
        assertEquals("doc.pdf", result.validCitations().get(0).documentName());
    }

    @Test
    void validate_NoSourceBrackets_ReturnsEmpty() {
        String answer = "This answer references source 1 but without brackets.";
        List<NexusContextBuilder.CitedChunk> sources = List.of();

        NexusCitationValidator.ValidationResult result = validator.validate(answer, sources);

        assertTrue(result.validCitations().isEmpty());
        assertTrue(result.invalidCitations().isEmpty());
    }

    @Test
    void validate_QuoteTruncatedTo200Chars() {
        String longContent = "A".repeat(500);
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.pdf",
                longContent, 1, "Intro", 0.9
        );
        String answer = "As per [SOURCE 1]";

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(1, result.validCitations().size());
        assertEquals(200, result.validCitations().get(0).quote().length(),
                "Quote should be truncated to 200 chars");
    }

    // --- Regression: non-deterministic LLM citation markers (F1 live-verify failure) ---
    // The model emitted fullwidth 【SOURCE 1】 (U+3010/U+3011); ASCII regex never matched -> 0 citations.

    @Test
    void normalize_FullwidthBrackets_FoldedToAscii() {
        assertEquals("answer [SOURCE 1] end", NexusCitationValidator.normalize("answer 【SOURCE 1】 end"));
        assertEquals("see [1]", NexusCitationValidator.normalize("see 【1】"));
        assertFalse(NexusCitationValidator.normalize("【SOURCE 1】").contains("【"));
    }

    @Test
    void validate_FullwidthBracketMarker_ResolvesCitation() {
        String answer = "Nexus uses PostgreSQL with the PGVector extension 【SOURCE 1】.";
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.txt",
                "Nexus uses PostgreSQL with the PGVector extension.", 1, "Intro", 0.95
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(1, result.validCitations().size(),
                "fullwidth 【SOURCE 1】 must normalize and resolve to source 1");
        assertEquals("doc.txt", result.validCitations().get(0).documentName());
        assertTrue(result.invalidCitations().isEmpty());
    }

    @Test
    void validate_NarrowNoBreakSpace_ResolvesCitation() {
        // U+202F between label and number — Java \s does not match it
        String answer = "Per [SOURCE\u202F1] it works.";
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.pdf",
                "Content", 1, "Intro", 0.9
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(1, result.validCitations().size());
        assertEquals(1, result.validCitations().get(0).number());
    }

    @Test
    void validate_MixedCaseLabel_ResolvesCitation() {
        String answer = "Nexus performs semantic search using PostgreSQL together with the PGVector extension [Source 1].";
        var source = new NexusContextBuilder.CitedChunk(
                1, UUID.randomUUID(), UUID.randomUUID(), "doc.txt",
                "Nexus performs semantic search using PostgreSQL together with the PGVector extension.",
                1, "Intro", 0.95
        );

        NexusCitationValidator.ValidationResult result = validator.validate(answer, List.of(source));

        assertEquals(1, result.validCitations().size());
        assertEquals("doc.txt", result.validCitations().get(0).documentName());
    }
}
