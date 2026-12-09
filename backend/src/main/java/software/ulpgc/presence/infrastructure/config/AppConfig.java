package software.ulpgc.presence.infrastructure.config;

import java.nio.file.Path;

public record AppConfig(
        int port,
        Path databasePath,
        Path eventLogDirectory,
        boolean seedSampleData
) {
    public static AppConfig fromEnvironment() {
        return fromArgsAndEnvironment(new String[0]);
    }

    public static AppConfig fromArgsAndEnvironment(String[] args) {
        int port = parseIntEnv("CONTROL_PRESENCIA_PORT", parseIntEnv("PORT", 8080));
        String dbPath = getEnvOrDefault("CONTROL_PRESENCIA_DB", "data/control-presencia.db");
        String eventDir = getEnvOrDefault("CONTROL_PRESENCIA_EVENT_LOG_DIR", "data/events");
        boolean seed = Boolean.parseBoolean(getEnvOrDefault("CONTROL_PRESENCIA_SEED", "true"));

        if (args != null) {
            for (String arg : args) {
                if (arg == null) continue;
                if (arg.startsWith("--port=")) {
                    try {
                        port = Integer.parseInt(arg.substring("--port=".length()).trim());
                    } catch (NumberFormatException ignored) {
                    }
                } else if (arg.startsWith("--db=")) {
                    dbPath = arg.substring("--db=".length()).trim();
                } else if (arg.startsWith("--log-dir=")) {
                    eventDir = arg.substring("--log-dir=".length()).trim();
                } else if (arg.startsWith("--seed=")) {
                    seed = Boolean.parseBoolean(arg.substring("--seed=".length()).trim());
                }
            }
        }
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
