package com.nexus.document.normalization;

import com.nexus.document.extraction.ExtractedDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes extracted document text:
 * - Unicode normalization (NFC)
 * - Line ending normalization (CRLF/CR → LF)
 * - Excessive whitespace collapse
 * - Repeated header/footer detection (simple heuristic)
 * - Empty block removal
 */
@Component
public class DocumentNormalizer {

    private static final Logger log = LoggerFactory.getLogger(DocumentNormalizer.class);

    private static final Pattern LINE_ENDINGS = Pattern.compile("\\r\\n|\\r");
    private static final Pattern EXCESSIVE_BLANK_LINES = Pattern.compile("\\n{3,}");
    private static final Pattern TRAILING_WHITESPACE = Pattern.compile("[ \\t]+$", Pattern.MULTILINE);
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("[ \\t]{2,}");

    /**
     * Normalize an extracted document's page contents.
     */
    public NormalizedDocument normalize(ExtractedDocument extracted) {
        List<NormalizedPage> pages = extracted.pages().stream()
                .map(this::normalizePage)
                .filter(p -> !p.content().isBlank()) // drop empty pages
                .toList();

        log.debug("Normalized '{}': {} → {} pages", extracted.mimeType(), extracted.pages().size(), pages.size());
        return new NormalizedDocument(pages, extracted.mimeType());
    }

    private NormalizedPage normalizePage(com.nexus.document.extraction.ExtractedPage page) {
        String content = page.content();

        // 1. Unicode NFC normalization
        content = java.text.Normalizer.normalize(content, java.text.Normalizer.Form.NFC);

        // 2. Normalize line endings to LF
        content = LINE_ENDINGS.matcher(content).replaceAll("\n");

        // 3. Collapse excessive blank lines (3+ → 2)
        content = EXCESSIVE_BLANK_LINES.matcher(content).replaceAll("\n\n");

        // 4. Trim trailing whitespace per line
        content = TRAILING_WHITESPACE.matcher(content).replaceAll("");

        // 5. Collapse multiple spaces/tabs (but preserve single newlines)
        content = MULTIPLE_SPACES.matcher(content).replaceAll(" ");

        // 6. Trim overall
        content = content.strip();

        return new NormalizedPage(page.pageNumber(), content);
    }

    /**
     * Simple heuristic to detect and strip repeated header/footer lines
     * that appear on most pages. Called after per-page normalization.
     */
    public NormalizedDocument stripRepeatedHeadersFooters(NormalizedDocument doc) {
        if (doc.pages().size() < 3) return doc; // need at least 3 pages

        // Find lines that appear on ≥ 80% of pages at start/end
        int threshold = (int) Math.ceil(doc.pages().size() * 0.8);

        // First line candidates
        var firstLineCounts = new java.util.HashMap<String, Integer>();
        var lastLineCounts = new java.util.HashMap<String, Integer>();

        for (NormalizedPage page : doc.pages()) {
            String[] lines = page.content().split("\n");
            if (lines.length == 0) continue;

            String first = lines[0].strip();
            if (!first.isBlank()) firstLineCounts.merge(first, 1, Integer::sum);

            String last = lines[lines.length - 1].strip();
            if (!last.isBlank()) lastLineCounts.merge(last, 1, Integer::sum);
        }

        String header = firstLineCounts.entrySet().stream()
                .filter(e -> e.getValue() >= threshold)
                .max(java.util.Map.Entry.comparingByValue())
                .map(java.util.Map.Entry::getKey)
                .orElse(null);

        String footer = lastLineCounts.entrySet().stream()
                .filter(e -> e.getValue() >= threshold)
                .max(java.util.Map.Entry.comparingByValue())
                .map(java.util.Map.Entry::getKey)
                .orElse(null);

        if (header == null && footer == null) return doc;

        List<NormalizedPage> cleaned = doc.pages().stream().map(page -> {
            String content = page.content();
            if (header != null) content = removeLine(content, header);
            if (footer != null) content = removeLine(content, footer);
            return new NormalizedPage(page.pageNumber(), content.strip());
        }).toList();

        log.debug("Stripped header='{}' footer='{}' from {} pages", header, footer, doc.pages().size());
        return new NormalizedDocument(cleaned, doc.mimeType());
    }

    private String removeLine(String content, String line) {
        // Remove exact line matches (allowing surrounding newlines)
        return content.replaceAll("(?m)^" + Pattern.quote(line) + "$\\n?", "");
    }

    /**
     * Normalized page result.
     */
    public record NormalizedPage(int pageNumber, String content) {}

    /**
     * Normalized document result.
     */
    public record NormalizedDocument(
            List<NormalizedPage> pages,
            String mimeType
    ) {}
}