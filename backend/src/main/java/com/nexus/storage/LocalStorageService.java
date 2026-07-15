package com.nexus.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;

/**
 * Local filesystem implementation. Files are stored under the configured
 * base directory using the key as a relative path.
 */
@Service
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);

    private final Path baseDir;

    public LocalStorageService(@Value("${nexus.storage.local-dir:./storage}") String localDir) {
        this.baseDir = Path.of(localDir);
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create storage directory: " + baseDir, e);
        }
        log.info("Local storage initialized at {}", baseDir.toAbsolutePath());
    }

    @Override
    public String store(String key, InputStream data, long size) {
        Path target = baseDir.resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(data, target, StandardCopyOption.REPLACE_EXISTING);
            return key;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file: " + key, e);
        }
    }

    @Override
    public InputStream retrieve(String key) {
        Path target = baseDir.resolve(key);
        if (!Files.exists(target)) {
            throw new RuntimeException("File not found in storage: " + key);
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read file from storage: " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(baseDir.resolve(key));
        } catch (IOException e) {
            log.warn("Failed to delete file from storage: {}", key, e);
        }
    }

    @Override
    public boolean exists(String key) {
        return Files.exists(baseDir.resolve(key));
    }
}
