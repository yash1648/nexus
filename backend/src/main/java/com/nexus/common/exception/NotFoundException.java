package com.nexus.common.exception;

/** 404 — resource does not exist or is not visible to the caller. */
public class NotFoundException extends NexusException {
    public NotFoundException(String message) {
        super(404, message);
    }
}
