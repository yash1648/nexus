package com.nexus.storage;

import java.io.InputStream;
import java.util.UUID;

/**
 * Pluggable file storage. V1 ships with local filesystem; production should
 * swap in an S3-compatible implementation without changing domain logic.
 */
public interface StorageService {

    /** Stores the file and returns the internal storage key/path. */
    String store(String key, InputStream data, long size);

    /** Returns an InputStream for reading a stored file. */
    InputStream retrieve(String key);

    /** Deletes a stored file. */
    void delete(String key);

    /** Whether a stored file exists. */
    boolean exists(String key);

    /**
     * Resolves the storage key for a document file.
     * Format: {@code spaceId/documentId/storedFilename}
     */
    static String documentKey(UUID knowledgeSpaceId, UUID documentId, String storedFilename) {
        return knowledgeSpaceId + "/" + documentId + "/" + storedFilename;
    }
}
