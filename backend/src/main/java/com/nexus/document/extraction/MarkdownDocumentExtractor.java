package com.nexus.document.extraction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Extracts text from Markdown files. Single page; Markdown structure
 * is preserved for downstream processing (headings become section titles).
 */
@Component
public class MarkdownDocumentExtractor implements DocumentExtractor {

    private static final Logger log = LoggerFactory.getLogger(MarkdownDocumentExtractor.class);

    @Override
    public boolean supports(String mimeType) {
        return "text/markdown".equals(mimeType) || "text/x-markdown".equals(mimeType);
    }

    @Override
    public ExtractedDocument extract(InputStream input, String filename) {
        try {
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
            log.info("Extracted Markdown '{}': {} chars", filename, text.length());
            return new ExtractedDocument(
                    List.of(new ExtractedPage(1, text)), 1, "text/markdown");
        } catch (IOException e) {
            throw new RuntimeException("Failed to extract Markdown file: " + filename, e);
        }
    }
}
