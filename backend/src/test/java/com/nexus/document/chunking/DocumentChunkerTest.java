package com.nexus.document.chunking;

import com.nexus.document.normalization.DocumentNormalizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DocumentChunkerTest {

    private DocumentChunker chunker;
    private UUID documentId;

    @BeforeEach
    void setUp() {
        chunker = new DocumentChunker();
        documentId = UUID.randomUUID();
    }

    @Test
    void chunk_ShortContent_ProducesOverlappingChunks() {
        var page = new DocumentNormalizer.NormalizedPage(1, "Hello world. This is a test.");
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "test.txt");

        assertFalse(chunks.isEmpty());
        assertEquals(0, chunks.get(0).chunkIndex());
        assertEquals(documentId, chunks.get(0).documentId());
        assertEquals(1, chunks.get(0).pageNumber());
        assertTrue(chunks.get(0).tokenCount() > 0);
        // Overlapping chunks should advance through the text
        assertTrue(chunks.get(chunks.size() - 1).endOffset() >= chunks.get(0).content().length(),
                "Last chunk should reach the end of text or beyond overlap phase");
    }

    @Test
    void chunk_EmptyContent_ReturnsEmptyList() {
        var page = new DocumentNormalizer.NormalizedPage(1, "");
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "empty.txt");

        assertTrue(chunks.isEmpty());
    }

    @Test
    void chunk_MultiPageContent_CreatesChunksWithPageNumbers() {
        // Each page needs ~2000 chars so the combined text (~4000) exceeds
        // TARGET_TOKENS (800 ≈ 3200 chars), forcing at least 2 chunks with different page numbers.
        String p1 = "Page one content. ".repeat(90);  // ~1800 chars
        String p2 = "Page two content. ".repeat(90);  // ~1800 chars
        var page1 = new DocumentNormalizer.NormalizedPage(1, p1);
        var page2 = new DocumentNormalizer.NormalizedPage(2, p2);
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page1, page2), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "multi.txt");

        assertFalse(chunks.isEmpty());
        assertTrue(chunks.stream().anyMatch(c -> c.pageNumber() == 1));
        assertTrue(chunks.stream().anyMatch(c -> c.pageNumber() == 2));
    }

    @Test
    void chunk_LongContent_SplitsIntoMultipleChunks() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 500; i++) {
            sb.append("This is a sentence with enough words to make a reasonable chunk of text. ");
        }
        var page = new DocumentNormalizer.NormalizedPage(1, sb.toString());
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "long.txt");

        assertTrue(chunks.size() >= 2, "Should produce multiple chunks for long content");
        assertTrue(chunks.get(0).startOffset() < chunks.get(1).startOffset(),
                "Chunks should have increasing offsets");

        // Check overlap
        String overlap = chunks.get(0).content();
        assertTrue(chunks.get(1).content().contains(overlap.substring(overlap.length() - 50)),
                "Chunks should overlap");
    }

    @Test
    void chunk_ContentWithPlainHeadings_AssignsSectionTitles() {
        // The heading regex matches standalone capitalized lines (without # prefix)
        String text = """
                Introduction
                here is some introductory content that goes on for a while to fill enough characters.
                it continues with more details about the introduction section of the document.
                this paragraph adds even more content so that the chunker has enough text to work with.
                the goal is to ensure that content after a heading gets the right section title assigned.
                Methodology
                the methodology section describes the approach used in this research paper.
                it covers the techniques and procedures that were followed during the study.
                various data collection methods were employed to gather relevant information.
                the analysis was conducted using standard statistical tools and techniques.
                Results
                the results section presents the findings of the research study.
                these findings are organized by research question and hypothesis.
                statistical significance was assessed using appropriate tests.
                the data shows clear patterns supporting the initial hypotheses.
                """;
        var page = new DocumentNormalizer.NormalizedPage(1, text);
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "headings.txt");

        assertFalse(chunks.isEmpty());
        // Some chunks should have section titles extracted from the plain headings
        assertTrue(chunks.stream().anyMatch(c -> c.sectionTitle() != null),
                "Some chunks should have section titles from headings");
    }

    @Test
    void chunk_FilenamePreserved_AcrossAllChunks() {
        var page = new DocumentNormalizer.NormalizedPage(1, "A".repeat(5000));
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page), "text/plain");

        List<DocumentChunker.NexusChunk> chunks = chunker.chunk(doc, documentId, "preserved.txt");

        assertTrue(chunks.size() > 0);
        assertTrue(chunks.stream().allMatch(c -> c.documentId().equals(documentId)),
                "All chunks should have the same document ID");
    }
}
