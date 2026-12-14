package com.sonora.http;

import com.sonora.exception.SonoraException;
import com.sonora.exception.UnauthorizedException;
import com.sonora.model.User;
import com.sonora.service.AuthService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * REST API router, auth filter, global exception handler, and static SPA file server.
 */
public final class Router implements HttpHandler {
    private record Route(String method, String[] segments, RouteHandler handler, boolean requireAuth) {}

    private final List<Route> routes = new ArrayList<>();
    private final AuthService authService;
    private final Path webRoot;

    private static final Map<String, String> MIME_TYPES = Map.ofEntries(
            Map.entry(".html", "text/html; charset=utf-8"),
            Map.entry(".css", "text/css; charset=utf-8"),
            Map.entry(".js", "application/javascript; charset=utf-8"),
            Map.entry(".json", "application/json; charset=utf-8"),
            Map.entry(".svg", "image/svg+xml"),
            Map.entry(".png", "image/png"),
            Map.entry(".jpg", "image/jpeg"),
            Map.entry(".webp", "image/webp"),
            Map.entry(".ico", "image/x-icon")
    );

    public Router(AuthService authService, Path webRoot) {
        this.authService = authService;
        this.webRoot = webRoot.toAbsolutePath().normalize();
    }

    public void get(String pattern, RouteHandler handler) { add("GET", pattern, handler, false); }
    public void getAuth(String pattern, RouteHandler handler) { add("GET", pattern, handler, true); }
    public void post(String pattern, RouteHandler handler) { add("POST", pattern, handler, false); }
    public void postAuth(String pattern, RouteHandler handler) { add("POST", pattern, handler, true); }
    public void putAuth(String pattern, RouteHandler handler) { add("PUT", pattern, handler, true); }
    public void deleteAuth(String pattern, RouteHandler handler) { add("DELETE", pattern, handler, true); }

    private void add(String method, String pattern, RouteHandler handler, boolean requireAuth) {
        routes.add(new Route(method, splitSegments(pattern), handler, requireAuth));
    }

    private static String[] splitSegments(String path) {
        String trimmed = path.replaceAll("^/+|/+$", "");
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        HttpContext ctx = new HttpContext(exchange, Map.of());
        try {
            if ("OPTIONS".equals(ctx.method())) {
                ctx.sendNoContent();
                return;
            }
            String reqPath = ctx.path();
            if (reqPath.startsWith("/api/")) {
                handleApi(exchange, reqPath);
            } else {
                serveStatic(ctx, reqPath);
            }
        } catch (SonoraException se) {
            ctx.sendJson(se.getStatusCode(), Map.of("ok", false, "error", se.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            ctx.sendJson(500, Map.of("ok", false, "error", "Internal server error: " + e.getMessage()));
        }
    }

    private void handleApi(HttpExchange exchange, String reqPath) throws Exception {
        String method = exchange.getRequestMethod().toUpperCase();
        String[] actual = splitSegments(reqPath);
        for (Route route : routes) {
            if (!route.method().equals(method)) continue;
            Map<String, String> params = match(route.segments(), actual);
            if (params != null) {
                HttpContext ctx = new HttpContext(exchange, params);
                String token = ctx.getBearerToken();
                if (!token.isEmpty()) {
                    authService.findUserByToken(token).ifPresent(ctx::setCurrentUser);
                }
                if (route.requireAuth() && ctx.getCurrentUser() == null) {
                    throw new UnauthorizedException("Please sign in to access this feature.");
                }
                route.handler().handle(ctx);
                return;
            }
        }
        new HttpContext(exchange, Map.of()).sendJson(404, Map.of("ok", false, "error", "API endpoint not found."));
    }

    private static Map<String, String> match(String[] pattern, String[] actual) {
        if (pattern.length != actual.length) return null;
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i].startsWith(":")) {
                params.put(pattern[i].substring(1), actual[i]);
            } else if (!pattern[i].equals(actual[i])) {
                return null;
            }
        }
        return params;
    }

    private void serveStatic(HttpContext ctx, String reqPath) throws IOException {
        String rel = reqPath.equals("/") ? "index.html" : reqPath.replaceFirst("^/+", "");
        Path target = webRoot.resolve(rel).normalize();
        if (!target.startsWith(webRoot) || !Files.exists(target) || Files.isDirectory(target)) {
            // Fallback to index.html for SPA client routes without file extensions
            if (!rel.contains(".")) {
                target = webRoot.resolve("index.html");
            } else {
                ctx.sendJson(404, Map.of("ok", false, "error", "Resource not found."));
                return;
            }
        }
        String fileName = target.getFileName().toString().toLowerCase();
        String mime = "application/octet-stream";
        for (Map.Entry<String, String> entry : MIME_TYPES.entrySet()) {
            if (fileName.endsWith(entry.getKey())) {
                mime = entry.getValue();
                break;
            }
        }
        ctx.sendBytes(200, mime, Files.readAllBytes(target));
    }
}
