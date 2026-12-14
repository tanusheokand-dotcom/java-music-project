package com.sonora.exception;

public class ValidationException extends SonoraException {
    public ValidationException(String message) { super(400, message); }
}
