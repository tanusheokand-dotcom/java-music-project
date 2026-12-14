package com.sonora.http;

import com.sonora.model.User;
import com.sonora.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Wraps HttpExchange with convenient JSON, query/path param, and auth helpers.
 */
public final class HttpContext {
    private final HttpExchange exchange;
    private final Map<String, String> pathParams;
    private final Map<String, String> queryParams;
    private String rawBody;
    private User currentUser;

    public HttpContext(HttpExchange exchange, Map<String, String> pathParams) {
        this.exchange = exchange;
        this.pathParams = pathParams;
        this.queryParams = parseQuery(exchange.getRequestURI().getRawQuery());
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isBlank()) return map;
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            } else if (!pair.isBlank()) {
                map.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return map;
    }

    public String method() { return exchange.getRequestMethod().toUpperCase(); }
    public String path() { return exchange.getRequestURI().getPath(); }
    public String pathParam(String name) { return pathParams.getOrDefault(name, ""); }
    public String queryParam(String name) { return queryParams.getOrDefault(name, ""); }
    public String queryParam(String name, String fallback) {
        String v = queryParams.get(name);
        return (v == null || v.isBlank()) ? fallback : v;
    }

    public String getBearerToken() {
        String auth = exchange.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        return "";
    }

    public User getCurrentUser() { return currentUser; }
    public void setCurrentUser(User currentUser) { this.currentUser = currentUser; }

    public String readBody() throws IOException {
        if (rawBody == null) {
            try (InputStream in = exchange.getRequestBody()) {
                rawBody = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        return rawBody;
    }

    public Map<String, Object> readJson() throws IOException {
        String body = readBody();
        if (body.isBlank()) return new HashMap<>();
        return JsonUtil.parseObject(body);
    }

    public void sendJson(int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        addCommonHeaders();
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    public void sendBytes(int status, String contentType, byte[] bytes) throws IOException {
        addCommonHeaders();
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    public void sendNoContent() throws IOException {
        addCommonHeaders();
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    private void addCommonHeaders() {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type,Authorization");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
    }
}
