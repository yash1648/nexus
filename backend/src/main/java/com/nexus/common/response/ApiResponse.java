package com.nexus.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Standard envelope for all successful and error JSON responses.
 *
 * <pre>
 * {
 *   "timestamp": "2026-07-12T10:00:00Z",
 *   "status": 200,
 *   "message": "ok",
 *   "data": { ... }
 * }
 * </pre>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        Instant timestamp,
        int status,
        String message,
        T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(Instant.now(), 200, "ok", data);
    }

    public static <T> ApiResponse<T> ok() {
        return new ApiResponse<>(Instant.now(), 200, "ok", null);
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>(Instant.now(), 201, "created", data);
    }

    public static <T> ApiResponse<T> noContent() {
        return new ApiResponse<>(Instant.now(), 204, "no content", null);
    }

    public static <T> ApiResponse<T> of(int status, String message, T data) {
        return new ApiResponse<>(Instant.now(), status, message, data);
    }
}
