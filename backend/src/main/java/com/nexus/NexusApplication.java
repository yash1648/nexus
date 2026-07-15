package com.nexus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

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
        SpringApplication.run(NexusApplication.class, args);
    }
}
