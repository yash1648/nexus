package com.nexus.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Bounded executor for background document ingestion. Keeps upload latency
 * low and prevents embedding work from starving the request pool.
 *
 * <p>V1 uses Spring-managed async; a message broker is explicitly out of
 * scope until the core RAG system is reliable (spec §17, §20).
 */
@Configuration
public class AsyncConfig {

    public static final String INGESTION_EXECUTOR = "ingestionExecutor";

    @Bean(name = INGESTION_EXECUTOR)
    public Executor ingestionExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("nexus-ingest-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
