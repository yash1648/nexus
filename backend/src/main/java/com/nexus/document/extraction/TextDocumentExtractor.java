package com.nexus.document.extraction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Extracts text from plain text files. Single page.
 */
@Component
public class TextDocumentExtractor implements DocumentExtractor {

    private static final Logger log = LoggerFactory.getLogger(TextDocumentExtractor.class);

    @Override
    public boolean supports(String mimeType) {
        return "text/plain".equals(mimeType);
    }

    @Override
    public ExtractedDocument extract(InputStream input, String filename) {
        try {
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
            log.info("Extracted text file '{}': {} chars", filename, text.length());
            return new ExtractedDocument(
                    List.of(new ExtractedPage(1, text)), 1, "text/plain");
        } catch (IOException e) {
            throw new RuntimeException("Failed to extract text file: " + filename, e);
        }
    }
}
