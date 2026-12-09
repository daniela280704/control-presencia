package software.ulpgc.presence.frontend.common;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.command.Command;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.ApiContractException;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.RegisterClockPayload;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class HttpPresenceGatewayTest {

    private HttpServer mockServer;
    private PresenceGateway gateway;

    @BeforeEach
    void setUp() throws IOException {
        mockServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockServer.createContext("/api/health", exchange -> {
            byte[] body = """
                    {"status":"UP","service":"control-presencia","version":"2.0.0","timestamp":"2026-12-09T10:00:00Z"}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        mockServer.createContext("/api/clock-events", exchange -> {
            byte[] body = """
                    {"status":404,"errorCode":"EMPLOYEE_NOT_FOUND","message":"Persona no encontrada","path":"/api/clock-events","timestamp":"2026-12-09T10:00:00Z"}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        mockServer.start();
        int port = mockServer.getAddress().getPort();
        gateway = new HttpPresenceGateway("http://localhost:" + port + "/api");
    }

    @AfterEach
    void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @Test
    void checkHealth_deserializesValidResponse() {
        HealthStatus health = gateway.checkHealth();
        assertEquals("UP", health.status());
        assertEquals("2.0.0", health.version());
    }

    @Test
    void errorResponse_mapsToApiContractExceptionWithErrorCode() {
        ApiContractException ex = assertThrows(ApiContractException.class, () ->
                gateway.registerClockEvent(new RegisterClockPayload("emp-inexistente", "IN", null, "KIOSK", "")));

        assertEquals(404, ex.status());
        assertEquals("EMPLOYEE_NOT_FOUND", ex.errorCode());
        assertEquals("Persona no encontrada", ex.getMessage());
    }

    @Test
    void frontendConfig_normalizesServerArgumentAndCommandExecutes() {
        FrontendConfig cfg = FrontendConfig.fromArgsAndEnvironment(new String[]{"--server=http://localhost:9090"});
        assertEquals("http://localhost:9090/api", cfg.apiBaseUrl());

        AtomicBoolean executed = new AtomicBoolean(false);
        Command cmd = () -> executed.set(true);
        cmd.execute();
        assertTrue(executed.get());
    }
}
