package com.sonora.exception;

public class ExternalApiException extends SonoraException {
    public ExternalApiException(String message, Throwable cause) { super(502, message, cause); }
}
