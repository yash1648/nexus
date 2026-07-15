package com.nexus.document.extraction;

import com.nexus.common.exception.BadRequestException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;

/**
 * Dispatches extraction to the appropriate {@link DocumentExtractor}
 * based on MIME type.
 */
@Service
public class ExtractionService {

    private final List<DocumentExtractor> extractors;

    public ExtractionService(List<DocumentExtractor> extractors) {
        this.extractors = extractors;
    }

    public ExtractedDocument extract(String mimeType, String filename, InputStream input) {
        return extractors.stream()
                .filter(e -> e.supports(mimeType))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("no extractor for MIME type: " + mimeType))
                .extract(input, filename);
    }
}
