package com.sonora.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages MySQL JDBC connections, schema bootstrap, and transactional blocks.
 */
public final class DatabaseConfig {
    private final AppConfig config;
    private final String jdbcUrl;
    private final String serverUrl;

    @FunctionalInterface
    public interface SqlTransaction<T> {
        T execute(Connection conn) throws SQLException;
    }

    public DatabaseConfig(AppConfig config) {
        this.config = config;
        this.serverUrl = String.format(
                "jdbc:mysql://%s:%d/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                config.getDbHost(), config.getDbPort());
        this.jdbcUrl = String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8",
                config.getDbHost(), config.getDbPort(), config.getDbName());
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC Driver not found on classpath.", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, config.getDbUser(), config.getDbPassword());
    }

    public <T> T withTransaction(SqlTransaction<T> action) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = action.execute(conn);
                conn.commit();
                return result;
            } catch (Exception e) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                if (e instanceof RuntimeException re) throw re;
                throw new IllegalStateException("Transaction failed: " + e.getMessage(), e);
            } finally {
                try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database connection failed: " + e.getMessage(), e);
        }
    }

    public void initializeSchemaIfEnabled() {
        if (!config.isAutoCreateSchema()) return;
        Path schemaPath = Path.of("sql", "schema.sql");
        if (!Files.exists(schemaPath)) {
            throw new IllegalStateException("Missing sql/schema.sql");
        }
        try {
            String rawSql = Files.readString(schemaPath);
            StringBuilder cleaned = new StringBuilder();
            for (String line : rawSql.split("\\R")) {
                String trimmed = line.trim();
                if (!trimmed.startsWith("--") && !trimmed.isEmpty()) {
                    cleaned.append(line).append('\n');
                }
            }
            String[] statements = cleaned.toString().split(";");
            try (Connection conn = DriverManager.getConnection(serverUrl, config.getDbUser(), config.getDbPassword());
                 Statement stmt = conn.createStatement()) {
                for (String sql : statements) {
                    String s = sql.trim();
                    if (!s.isEmpty()) {
                        stmt.execute(s);
                    }
                }
            }
        } catch (IOException | SQLException e) {
            throw new IllegalStateException(
                    "Failed to initialize MySQL schema on " + config.getDbHost() + ":" + config.getDbPort()
                    + " as user '" + config.getDbUser() + "'. Update db.user / db.password in config/sonora.properties "
                    + "(or set SONORA_DB_PASS). Cause: " + e.getMessage(), e);
        }
    }
}
