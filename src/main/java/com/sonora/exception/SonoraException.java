package com.sonora.exception;

/**
 * Base runtime exception for domain and API errors with HTTP status mapping.
 */
public class SonoraException extends RuntimeException {
    private final int statusCode;

    public SonoraException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public SonoraException(int statusCode, String message, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
