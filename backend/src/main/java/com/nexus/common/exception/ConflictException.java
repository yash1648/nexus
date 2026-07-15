package com.nexus.common.exception;

/** 409 — request conflicts with current state (duplicate, etc.). */
public class ConflictException extends NexusException {
    public ConflictException(String message) {
        super(409, message);
    }
}
