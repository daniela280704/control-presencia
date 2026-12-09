package software.ulpgc.presence.frontend.common.config;

public record FrontendConfig(String apiBaseUrl) {

    public static final String DEFAULT_API_BASE_URL = "http://localhost:8080/api";

    public static FrontendConfig fromArgsAndEnvironment(String[] args) {
        String url = resolveDefaultUrl();
        if (args != null) {
            for (String arg : args) {
                if (arg == null) continue;
                if (arg.startsWith("--server=")) {
                    url = normalizeApiUrl(arg.substring("--server=".length()).trim());
                } else if (arg.startsWith("--api=")) {
                    url = normalizeApiUrl(arg.substring("--api=".length()).trim());
                }
            }
        }
        return new FrontendConfig(normalizeApiUrl(url));
    }

    private static String resolveDefaultUrl() {
        String sysProp = System.getProperty("CONTROL_PRESENCIA_API_URL");
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim();
        }
        String env = System.getenv("CONTROL_PRESENCIA_API_URL");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return DEFAULT_API_BASE_URL;
    }

    static String normalizeApiUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_API_BASE_URL;
        }
        String cleaned = raw.trim().replaceAll("/+$", "");
        return cleaned.endsWith("/api") ? cleaned : cleaned + "/api";
    }
}
