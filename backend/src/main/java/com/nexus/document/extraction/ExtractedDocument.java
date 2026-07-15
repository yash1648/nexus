package com.nexus.document.extraction;

import java.util.List;

/**
 * Raw content extracted from a document, before normalization.
 *
 * @param pages Ordered pages with their text content and optional metadata.
 * @param pageCount Total number of pages detected.
 * @param mimeType Source MIME type.
 */
public record ExtractedDocument(
        List<ExtractedPage> pages,
        int pageCount,
        String mimeType
) {}
