package com.hostelfinder.exception;

/** Thrown when the client sent something invalid or an action is not allowed in the current state (HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
