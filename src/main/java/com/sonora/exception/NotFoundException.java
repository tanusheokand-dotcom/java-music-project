package com.sonora.exception;

public class NotFoundException extends SonoraException {
    public NotFoundException(String message) { super(404, message); }
}
