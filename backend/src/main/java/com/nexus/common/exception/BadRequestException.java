package com.nexus.common.exception;

/** 400 — malformed or invalid request beyond bean validation. */
public class BadRequestException extends NexusException {
    public BadRequestException(String message) {
        super(400, message);
    }
}
