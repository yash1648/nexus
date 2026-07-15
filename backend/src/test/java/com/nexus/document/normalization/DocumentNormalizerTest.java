package com.nexus.document.normalization;

import com.nexus.document.extraction.ExtractedDocument;
import com.nexus.document.extraction.ExtractedPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocumentNormalizerTest {

    private DocumentNormalizer normalizer;

    @BeforeEach
    void setUp() {
        normalizer = new DocumentNormalizer();
    }

    @Test
    void normalize_EmptyPage_RemovesEmptyPages() {
        var page = new ExtractedPage(1, "");
        var doc = new ExtractedDocument(List.of(page), 1, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        assertTrue(result.pages().isEmpty(), "Empty pages should be filtered out");
    }

    @Test
    void normalize_CarriageReturns_ConvertedToLf() {
        var page = new ExtractedPage(1, "hello\r\nworld\r\n");
        var doc = new ExtractedDocument(List.of(page), 1, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        assertFalse(result.pages().isEmpty());
        String content = result.pages().get(0).content();
        assertFalse(content.contains("\r"), "CR characters should be removed");
    }

    @Test
    void normalize_ExcessiveBlankLines_CollapsedToTwo() {
        var page = new ExtractedPage(1, "line1\n\n\n\n\nline2");
        var doc = new ExtractedDocument(List.of(page), 1, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        String content = result.pages().get(0).content();
        assertTrue(content.contains("\n\n"), "Should have double newlines");
        assertFalse(content.contains("\n\n\n"), "Should not have triple+ newlines");
    }

    @Test
    void normalize_TrailingWhitespace_TrimmedPerLine() {
        var page = new ExtractedPage(1, "hello   \nworld  \n");
        var doc = new ExtractedDocument(List.of(page), 1, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        String content = result.pages().get(0).content();
        assertFalse(content.contains("hello   "), "Trailing spaces should be trimmed");
        assertFalse(content.contains("world  "), "Trailing spaces should be trimmed");
    }

    @Test
    void normalize_MultipleSpaces_CollapsedToSingle() {
        var page = new ExtractedPage(1, "hello    world    foo");
        var doc = new ExtractedDocument(List.of(page), 1, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        String content = result.pages().get(0).content();
        assertEquals("hello world foo", content);
    }

    @Test
    void normalize_MultiplePages_AllProcessed() {
        var page1 = new ExtractedPage(1, "First page content");
        var page2 = new ExtractedPage(2, "Second page content");
        var page3 = new ExtractedPage(3, "Third page content");
        var doc = new ExtractedDocument(List.of(page1, page2, page3), 3, "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        assertEquals(3, result.pages().size());
        assertEquals("First page content", result.pages().get(0).content());
        assertEquals(1, result.pages().get(0).pageNumber());
        assertEquals(2, result.pages().get(1).pageNumber());
        assertEquals(3, result.pages().get(2).pageNumber());
    }

    @Test
    void normalize_MimeTypePreserved() {
        var page = new ExtractedPage(1, "content");
        var doc = new ExtractedDocument(List.of(page), 1, "application/pdf");

        DocumentNormalizer.NormalizedDocument result = normalizer.normalize(doc);

        assertEquals("application/pdf", result.mimeType());
    }

    @Test
    void stripRepeatedHeadersFooters_RemovesRepeatedLines() {
        var page1 = new DocumentNormalizer.NormalizedPage(1, "Header\nPage one content\nFooter");
        var page2 = new DocumentNormalizer.NormalizedPage(2, "Header\nPage two content\nFooter");
        var page3 = new DocumentNormalizer.NormalizedPage(3, "Header\nPage three content\nFooter");
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page1, page2, page3), "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.stripRepeatedHeadersFooters(doc);

        assertEquals(3, result.pages().size());
        assertTrue(result.pages().get(0).content().contains("Page one content"));
        assertFalse(result.pages().get(0).content().contains("Header"),
                "Repeated header should be stripped");
    }

    @Test
    void stripRepeatedHeadersFooters_FewPages_ReturnsSame() {
        var page1 = new DocumentNormalizer.NormalizedPage(1, "Header\nPage one content");
        var page2 = new DocumentNormalizer.NormalizedPage(2, "Header\nPage two content");
        var doc = new DocumentNormalizer.NormalizedDocument(List.of(page1, page2), "text/plain");

        DocumentNormalizer.NormalizedDocument result = normalizer.stripRepeatedHeadersFooters(doc);

        // Need at least 3 pages to strip
        assertEquals(2, result.pages().size());
    }
}
