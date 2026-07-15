package com.nexus.document.event;

import java.util.UUID;

/**
 * Published when a document is uploaded and its row has been committed, so the
 * background ingestion can safely read it. Firing ingestion inside the upload
 * transaction instead would race the commit and fail the lookup.
 */
public record DocumentUploadedEvent(UUID documentId) {
}
