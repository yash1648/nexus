package com.nexus.document.extraction;

/**
 * A single extracted page.
 *
 * @param pageNumber 1-based page number.
 * @param content Raw text content of the page.
 */
public record ExtractedPage(
        int pageNumber,
        String content
) {}