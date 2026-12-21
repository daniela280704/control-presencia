package software.ulpgc.presence.infrastructure.config;

public class ApplicationMain {
    public static void main(String[] args) {
        AppConfig config = AppConfig.fromArgsAndEnvironment(args);
        PresenceBackendApplication app = new PresenceBackendApplication(config);
        int port = app.start();

        System.out.println("=========================================================");
        System.out.println("  Presence Control - Hexagonal Backend (Java 17)");
        System.out.println("  REST API listening at  : http://localhost:" + port + "/api");
        System.out.println("  Healthcheck            : http://localhost:" + port + "/api/health");
        System.out.println("  SQLite database        : " + config.databasePath());
        System.out.println("  Daily clock event log  : " + config.eventLogDirectory());
        System.out.println("=========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
    }
}
