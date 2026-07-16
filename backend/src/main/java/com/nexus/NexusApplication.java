package com.nexus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Nexus — provider-agnostic AI knowledge workspace.
 *
 * <p>Entry point for the Spring Boot backend. RAG orchestration, document
 * ingestion, authentication, and the REST/SSE API all run inside this JVM;
 * no Python microservice is required.
 */
@SpringBootApplication
@EnableAsync
public class NexusApplication {

    public static void main(String[] args) {
        loadDotEnv();
        SpringApplication.run(NexusApplication.class, args);
    }

    /**
     * Loads .env from the project root into system properties so that
     * {@code ${...}} placeholders in application.yml resolve correctly.
     * Does NOT override existing OS environment variables.
     */
    private static void loadDotEnv() {
        File envFile = findEnvFile();
        if (envFile == null) {
            System.err.println("Warning: .env not found (checked ./.env, ../.env, backend/.env)");
            return;
        }

        try {
            Properties props = new Properties();
            try (FileReader reader = new FileReader(envFile, StandardCharsets.UTF_8)) {
                props.load(reader);
            }

            int loaded = 0;
            for (String key : props.stringPropertyNames()) {
                if (System.getenv(key) == null && System.getProperty(key) == null) {
                    System.setProperty(key, props.getProperty(key));
                    loaded++;
                }
            }
            System.out.println("Loaded " + loaded + " entries from " + envFile.getName());
        } catch (IOException e) {
            System.err.println("Warning: Failed to load .env: " + e.getMessage());
        }
    }

    /** Search common locations for the .env file. */
    private static File findEnvFile() {
        String[] candidates = { ".env", "../.env", "backend/.env" };
        for (String path : candidates) {
            File f = new File(path);
            if (f.isFile()) return f;
        }
        return null;
    }
}
