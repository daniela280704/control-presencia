package software.ulpgc.presence.infrastructure.config;

import java.nio.file.Path;

public record AppConfig(
        int port,
        Path databasePath,
        Path eventLogDirectory,
        boolean seedSampleData
) {
    public static AppConfig fromEnvironment() {
        int port = parseIntEnv("CONTROL_PRESENCIA_PORT", parseIntEnv("PORT", 8080));
        String dbPath = getEnvOrDefault("CONTROL_PRESENCIA_DB", "data/control-presencia.db");
        String eventDir = getEnvOrDefault("CONTROL_PRESENCIA_EVENT_LOG_DIR", "data/events");
        boolean seed = Boolean.parseBoolean(getEnvOrDefault("CONTROL_PRESENCIA_SEED", "true"));
        return new AppConfig(port, Path.of(dbPath), Path.of(eventDir), seed);
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String sysProp = System.getProperty(key);
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim();
        }
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return defaultValue;
    }

    private static int parseIntEnv(String key, int defaultValue) {
        String value = getEnvOrDefault(key, "");
        if (value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
