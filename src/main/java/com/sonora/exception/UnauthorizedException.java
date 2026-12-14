package com.sonora.exception;

public class UnauthorizedException extends SonoraException {
    public UnauthorizedException(String message) { super(401, message); }
}
