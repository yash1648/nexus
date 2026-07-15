package com.nexus.document.chunking;

import com.nexus.document.normalization.DocumentNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chunks normalized document text into overlapping token windows.
 * <p>
 * Strategy: prefer semantic boundaries (headings → paragraphs → sentences)
 * with a target of 700-1000 tokens and 100-150 token overlap.
 */
@Component
public class DocumentChunker {

    private static final Logger log = LoggerFactory.getLogger(DocumentChunker.class);

    private static final int TARGET_TOKENS = 800;
    private static final int MIN_TOKENS = 200;
    private static final int OVERLAP_TOKENS = 120;
    private static final int MAX_TOKENS = 1200;

    // Heading pattern: # ## ### or markdown-like
    private static final Pattern HEADING = Pattern.compile("(?m)^(#{1,6}|[A-Z][A-Za-z0-9\\s]{2,}:?)\\s*$");
    // Paragraph break: blank line
    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
    // Sentence end (simple heuristic)
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?]\\s+");

    /**
     * Chunk a normalized document into overlapping token windows.
     */
    public List<NexusChunk> chunk(DocumentNormalizer.NormalizedDocument normalized, UUID documentId, String filename) {
        // Concatenate all pages with page markers
        StringBuilder fullText = new StringBuilder();
        List<PageMarker> pageMarkers = new ArrayList<>();

        int offset = 0;
        for (DocumentNormalizer.NormalizedPage page : normalized.pages()) {
            if (page.content().isBlank()) continue;
            pageMarkers.add(new PageMarker(page.pageNumber(), offset));
            fullText.append(page.content()).append("\n\n");
            offset = fullText.length();
        }

        String text = fullText.toString().strip();
        if (text.isBlank()) {
            log.warn("Document {} has no content after normalization", documentId);
            return List.of();
        }

        // Find semantic boundaries
        List<Boundary> boundaries = findBoundaries(text);

        // Build chunks
        List<NexusChunk> chunks = buildChunks(text, boundaries, documentId, filename, pageMarkers);

        log.info("Chunked document {} into {} chunks (target {} tokens)", documentId, chunks.size(), TARGET_TOKENS);
        return chunks;
    }

    private List<Boundary> findBoundaries(String text) {
        List<Boundary> boundaries = new ArrayList<>();
        boundaries.add(new Boundary(0, BoundaryType.DOC_START));

        // Headings
        Matcher m = HEADING.matcher(text);
        while (m.find()) {
            boundaries.add(new Boundary(m.start(), BoundaryType.HEADING));
        }

        // Paragraphs
        m = PARAGRAPH_BREAK.matcher(text);
        while (m.find()) {
            boundaries.add(new Boundary(m.start(), BoundaryType.PARAGRAPH));
        }

        // Sentences (only as fallback, don't add all)
        m = SENTENCE_END.matcher(text);
        int sentenceCount = 0;
        while (m.find()) {
            sentenceCount++;
            if (sentenceCount % 5 == 0) { // sample every 5th sentence
                boundaries.add(new Boundary(m.end(), BoundaryType.SENTENCE));
            }
        }

        boundaries.add(new Boundary(text.length(), BoundaryType.DOC_END));
        boundaries.sort(java.util.Comparator.comparingInt(b -> b.offset));
        return boundaries;
    }

    private List<NexusChunk> buildChunks(String text, List<Boundary> boundaries,
                                          UUID documentId, String filename, List<PageMarker> pageMarkers) {
        List<NexusChunk> chunks = new ArrayList<>();
        int chunkIndex = 0;
        int searchStart = 0;

        while (searchStart < text.length()) {
            // Find chunk end: target tokens ahead, preferring semantic boundary
            int targetEnd = Math.min(searchStart + estimateTokensToChars(TARGET_TOKENS), text.length());
            int chunkEnd = findBestBoundary(boundaries, searchStart, targetEnd, text.length());

            // Ensure minimum size
            if (chunkEnd - searchStart < estimateTokensToChars(MIN_TOKENS)) {
                chunkEnd = Math.min(searchStart + estimateTokensToChars(MAX_TOKENS), text.length());
            }

            String chunkText = text.substring(searchStart, chunkEnd).strip();
            if (chunkText.isBlank()) {
                searchStart = chunkEnd;
                continue;
            }

            // Find page/section for this chunk
            int pageNumber = findPageNumber(searchStart, pageMarkers);
            String sectionTitle = findSectionTitle(text, searchStart, boundaries);

            // Estimate token count
            int tokenCount = estimateTokenCount(chunkText);

            NexusChunk chunk = new NexusChunk(
                    documentId,
                    chunkIndex,
                    chunkText,
                    pageNumber,
                    sectionTitle,
                    tokenCount,
                    searchStart,
                    chunkEnd
            );
            chunks.add(chunk);
            chunkIndex++;

            // Next chunk starts at overlap; if the overlap is larger than the
            // remaining text (e.g. a short document), advance past this chunk
            // instead of inching forward one character at a time.
            int overlapChars = estimateTokensToChars(OVERLAP_TOKENS);
            int nextStart = chunkEnd - overlapChars;
            if (nextStart <= searchStart) {
                nextStart = chunkEnd;
            }
            searchStart = nextStart;

            // If we're at the end, break
            if (searchStart >= text.length()) break;
        }

        return chunks;
    }

    private int findBestBoundary(List<Boundary> boundaries, int start, int targetEnd, int textLength) {
        // Find the boundary closest to targetEnd but after start
        int best = targetEnd;
        BoundaryType bestType = BoundaryType.CHARACTER;

        for (Boundary b : boundaries) {
            if (b.offset <= start) continue;
            if (b.offset > textLength) break;

            // Prefer higher-priority boundaries near target
            int dist = Math.abs(b.offset - targetEnd);
            if (dist < Math.abs(best - targetEnd) || (dist == Math.abs(best - targetEnd) && b.type.priority > bestType.priority)) {
                best = b.offset;
                bestType = b.type;
            }

            // Stop searching once we're well past target
            if (b.offset > targetEnd + estimateTokensToChars(200)) break;
        }

        return best;
    }

    private int findPageNumber(int offset, List<PageMarker> pageMarkers) {
        int page = 1;
        for (PageMarker pm : pageMarkers) {
            if (pm.offset <= offset) page = pm.pageNumber;
            else break;
        }
        return page;
    }

    private String findSectionTitle(String text, int offset, List<Boundary> boundaries) {
        // Find nearest preceding heading
        for (int i = boundaries.size() - 1; i >= 0; i--) {
            Boundary b = boundaries.get(i);
            if (b.offset < offset && b.type == BoundaryType.HEADING) {
                int lineStart = text.lastIndexOf('\n', b.offset) + 1;
                int lineEnd = text.indexOf('\n', b.offset);
                if (lineEnd == -1) lineEnd = text.length();
                String heading = text.substring(lineStart, lineEnd).strip();
                heading = heading.replaceAll("^#{1,6}\\s*", "").strip();
                return heading.isBlank() ? null : heading;
            }
        }
        return null;
    }

    // Rough heuristic: ~4 chars per token for English
    private int estimateTokensToChars(int tokens) {
        return tokens * 4;
    }

    private int estimateTokenCount(String text) {
        return Math.max(1, text.length() / 4);
    }

    enum BoundaryType {
        DOC_START(0), CHARACTER(1), SENTENCE(2), PARAGRAPH(3), HEADING(4), DOC_END(5);
        final int priority;
        BoundaryType(int p) { priority = p; }
    }

    record Boundary(int offset, BoundaryType type) {}

    record PageMarker(int pageNumber, int offset) {}

    /**
     * Chunk output for indexing.
     */
    public record NexusChunk(
            UUID documentId,
            int chunkIndex,
            String content,
            Integer pageNumber,
            String sectionTitle,
            Integer tokenCount,
            Integer startOffset,
            Integer endOffset
    ) {}
}