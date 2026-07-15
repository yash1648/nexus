package com.nexus.document.extraction;

import java.io.InputStream;

/**
 * Strategy interface for extracting text from a specific document format.
 */
public interface DocumentExtractor {

    /** Whether this extractor supports the given MIME type. */
    boolean supports(String mimeType);

    /** Extract text from the document input stream. */
    ExtractedDocument extract(InputStream input, String filename);
}
