package com.nexus.common.exception;

/** 403 — caller is authenticated but lacks access. */
public class ForbiddenException extends NexusException {
    public ForbiddenException(String message) {
        super(403, message);
    }
}
