package com.nexus.common.exception;

/** 401 — authentication required or credentials invalid. */
public class UnauthorizedException extends NexusException {
    public UnauthorizedException(String message) {
        super(401, message);
    }
}
