package com.sonora.exception;

public class ConflictException extends SonoraException {
    public ConflictException(String message) { super(409, message); }
}
