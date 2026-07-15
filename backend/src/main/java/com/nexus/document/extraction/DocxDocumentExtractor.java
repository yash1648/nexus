package com.nexus.document.extraction;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts text from DOCX files using Apache POI.
 * DOCX has no concept of "pages" in the format itself, so the entire
 * document is returned as a single page with pageCount=1.
 */
@Component
public class DocxDocumentExtractor implements DocumentExtractor {

    private static final Logger log = LoggerFactory.getLogger(DocxDocumentExtractor.class);

    private static final String DOCX_MIME =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Override
    public boolean supports(String mimeType) {
        return DOCX_MIME.equals(mimeType);
    }

    @Override
    public ExtractedDocument extract(InputStream input, String filename) {
        try (XWPFDocument doc = new XWPFDocument(input)) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph para : doc.getParagraphs()) {
                sb.append(para.getText()).append("\n\n");
            }
            String text = sb.toString().trim();
            log.info("Extracted DOCX '{}': {} chars", filename, text.length());
            return new ExtractedDocument(
                    List.of(new ExtractedPage(1, text)), 1, DOCX_MIME);
        } catch (IOException e) {
            throw new RuntimeException("Failed to extract DOCX: " + filename, e);
        }
    }
}
