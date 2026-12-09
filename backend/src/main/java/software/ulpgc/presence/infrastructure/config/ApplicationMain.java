package software.ulpgc.presence.infrastructure.config;

public class ApplicationMain {
    public static void main(String[] args) {
        AppConfig config = AppConfig.fromArgsAndEnvironment(args);
        PresenceBackendApplication app = new PresenceBackendApplication(config);
        int port = app.start();

        System.out.println("=========================================================");
        System.out.println("  Control de Presencia - Backend Hexagonal (Java 17)");
        System.out.println("  API REST escuchando en : http://localhost:" + port + "/api");
        System.out.println("  Healthcheck            : http://localhost:" + port + "/api/health");
        System.out.println("  Base de datos SQLite   : " + config.databasePath());
        System.out.println("  Log diario de fichajes : " + config.eventLogDirectory());
        System.out.println("=========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
    }
}
