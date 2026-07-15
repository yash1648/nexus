package com.nexus.document.entity;

/**
 * Document processing lifecycle. Each status maps to a Flyway-managed enum
 * value persisted as a string in the {@code documents.status} column.
 *
 * <p>Processing transitions:
 * UPLOADED → VALIDATING → STORED → EXTRACTING → NORMALIZING →
 * CHUNKING → EMBEDDING → INDEXING → READY
 *
 * Any stage may transition to FAILED.
 */
public enum DocumentStatus {
    UPLOADED,
    VALIDATING,
    STORED,
    EXTRACTING,
    NORMALIZING,
    CHUNKING,
    EMBEDDING,
    INDEXING,
    READY,
    FAILED
}
