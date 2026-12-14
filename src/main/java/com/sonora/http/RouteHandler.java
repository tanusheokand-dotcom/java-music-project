package com.sonora.http;

@FunctionalInterface
public interface RouteHandler {
    void handle(HttpContext ctx) throws Exception;
}
