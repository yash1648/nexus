package com.nexus.common.exception;

/**
 * Base class for all Nexus domain exceptions. Carries an HTTP status.
 */
public class NexusException extends RuntimeException {

    private final int status;

    public NexusException(int status, String message) {
        super(message);
        this.status = status;
    }

    public NexusException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
