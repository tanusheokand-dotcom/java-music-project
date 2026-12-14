package com.sonora.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Loads application configuration from config/sonora.properties with environment overrides.
 */
public final class AppConfig {
    private final int serverPort;
    private final String dbHost;
    private final int dbPort;
    private final String dbName;
    private final String dbUser;
    private final String dbPassword;
    private final boolean autoCreateSchema;

    private AppConfig(Properties props) {
        this.serverPort = Integer.parseInt(envOrProp("SONORA_PORT", props, "server.port", "8080"));
        this.dbHost = envOrProp("SONORA_DB_HOST", props, "db.host", "localhost");
        this.dbPort = Integer.parseInt(envOrProp("SONORA_DB_PORT", props, "db.port", "3306"));
        this.dbName = envOrProp("SONORA_DB_NAME", props, "db.name", "sonora_db");
        this.dbUser = envOrProp("SONORA_DB_USER", props, "db.user", "root");
        this.dbPassword = envOrProp("SONORA_DB_PASS", props, "db.password", "");
        this.autoCreateSchema = Boolean.parseBoolean(envOrProp("SONORA_DB_AUTO", props, "db.autoCreate", "true"));
    }

    public static AppConfig load() {
        Properties props = new Properties();
        Path path = Path.of("config", "sonora.properties");
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read config/sonora.properties", e);
            }
        }
        return new AppConfig(props);
    }

    private static String envOrProp(String envKey, Properties props, String propKey, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        return propVal != null ? propVal.trim() : fallback;
    }

    public int getServerPort() { return serverPort; }
    public String getDbHost() { return dbHost; }
    public int getDbPort() { return dbPort; }
    public String getDbName() { return dbName; }
    public String getDbUser() { return dbUser; }
    public String getDbPassword() { return dbPassword; }
    public boolean isAutoCreateSchema() { return autoCreateSchema; }
}
