package com.nexus.document.extraction;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts text from PDF files using Apache PDFBox, splitting by page.
 */
@Component
public class PdfDocumentExtractor implements DocumentExtractor {

    private static final Logger log = LoggerFactory.getLogger(PdfDocumentExtractor.class);

    @Override
    public boolean supports(String mimeType) {
        return "application/pdf".equals(mimeType);
    }

    @Override
    public ExtractedDocument extract(InputStream input, String filename) {
        try (PDDocument document = Loader.loadPDF(input.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            int pageCount = document.getNumberOfPages();
            List<ExtractedPage> pages = new ArrayList<>(pageCount);
            for (int i = 1; i <= pageCount; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String text = stripper.getText(document).trim();
                pages.add(new ExtractedPage(i, text));
            }
            log.info("Extracted {} pages from PDF '{}'", pageCount, filename);
            return new ExtractedDocument(pages, pageCount, "application/pdf");
        } catch (IOException e) {
            throw new RuntimeException("Failed to extract PDF: " + filename, e);
        }
    }
}
