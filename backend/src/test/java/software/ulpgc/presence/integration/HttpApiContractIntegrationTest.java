package software.ulpgc.presence.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.presence.infrastructure.config.AppConfig;
import software.ulpgc.presence.infrastructure.config.PresenceBackendApplication;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class HttpApiContractIntegrationTest {

    @TempDir
    Path tempDir;

    private PresenceBackendApplication backend;
    private HttpClient http;
    private ObjectMapper mapper;
    private String baseUrl;

    @BeforeEach
    void setUp() {
        backend = new PresenceBackendApplication(new AppConfig(
                0,
                tempDir.resolve("http-test.db"),
                tempDir.resolve("events"),
                true
        ));
        int port = backend.start();
        baseUrl = "http://localhost:" + port + "/api";
        http = HttpClient.newHttpClient();
        mapper = new ObjectMapper();
    }

    @AfterEach
    void tearDown() {
        backend.stop();
    }

    @Test
    void healthAndSeededData_exposeThreeScheduleTypesAndEmployees() throws Exception {
        HttpResponse<String> health = get("/health");
        assertEquals(200, health.statusCode());
        assertEquals("UP", mapper.readTree(health.body()).get("status").asText());

        HttpResponse<String> schedules = get("/schedules");
        assertEquals(200, schedules.statusCode());
        JsonNode scheduleArray = mapper.readTree(schedules.body());
        assertEquals(3, scheduleArray.size());
    }

    @Test
    void errorContract_coversUnknownEmployeeDuplicateOutWithoutInNoScheduleAndOutOfPeriod() throws Exception {
        // 1. Persona inexistente -> 404 EMPLOYEE_NOT_FOUND
        HttpResponse<String> unknown = post("/clock-events", """
                {"employeeId":"emp-no-existe","type":"IN","origin":"KIOSK"}
                """);
        assertEquals(404, unknown.statusCode());
        assertEquals("EMPLOYEE_NOT_FOUND", mapper.readTree(unknown.body()).get("errorCode").asText());

        // 2. Horario no asignado -> 422 SCHEDULE_NOT_ASSIGNED
        HttpResponse<String> noSchedule = post("/clock-events", """
                {"employeeId":"emp-sin-horario","type":"IN","timestamp":"2026-12-07T08:00:00","origin":"WEB"}
                """);
        assertEquals(422, noSchedule.statusCode());
        assertEquals("SCHEDULE_NOT_ASSIGNED", mapper.readTree(noSchedule.body()).get("errorCode").asText());

        // 3. Fecha fuera de periodo -> 422 DATE_OUT_OF_PERIOD
        HttpResponse<String> outOfPeriod = post("/clock-events", """
                {"employeeId":"emp-oficina-01","type":"IN","timestamp":"2020-01-10T08:00:00","origin":"WEB"}
                """);
        assertEquals(422, outOfPeriod.statusCode());
        assertEquals("DATE_OUT_OF_PERIOD", mapper.readTree(outOfPeriod.body()).get("errorCode").asText());

        // 4. Salida sin entrada previa -> 409 INCOHERENT_CLOCK_EVENT
        LocalDate testDay = LocalDate.now().plusDays(2);
        HttpResponse<String> outWithoutIn = post("/clock-events", String.format("""
                {"employeeId":"emp-hosp-02","type":"OUT","timestamp":"%sT15:00:00","origin":"KIOSK"}
                """, testDay));
        assertEquals(409, outWithoutIn.statusCode());
        assertEquals("INCOHERENT_CLOCK_EVENT", mapper.readTree(outWithoutIn.body()).get("errorCode").asText());

        // 5. Fichaje válido + Fichaje duplicado -> 201 y luego 409 DUPLICATE_CLOCK_EVENT
        HttpResponse<String> firstIn = post("/clock-events", String.format("""
                {"employeeId":"emp-hosp-02","type":"IN","timestamp":"%sT08:00:00","origin":"KIOSK"}
                """, testDay));
        assertEquals(201, firstIn.statusCode());

        HttpResponse<String> duplicateIn = post("/clock-events", String.format("""
                {"employeeId":"emp-hosp-02","type":"IN","timestamp":"%sT08:00:30","origin":"KIOSK"}
                """, testDay));
        assertEquals(409, duplicateIn.statusCode());
        assertEquals("DUPLICATE_CLOCK_EVENT", mapper.readTree(duplicateIn.body()).get("errorCode").asText());

        // 6. Datos incompletos -> 400 INVALID_DATA
        HttpResponse<String> invalid = post("/clock-events", """
                {"employeeId":"","type":"IN"}
                """);
        assertEquals(400, invalid.statusCode());
        assertEquals("INVALID_DATA", mapper.readTree(invalid.body()).get("errorCode").asText());
    }

    @Test
    void incidentJustificationAndCsvExport_workEndToEnd() throws Exception {
        // Consultar incidencias abiertas generadas por el seeder
        HttpResponse<String> listRes = get("/incidents?status=OPEN");
        assertEquals(200, listRes.statusCode());
        JsonNode incidents = mapper.readTree(listRes.body());
        assertTrue(incidents.size() > 0, "Debe haber al menos una incidencia abierta de ejemplo");

        String incidentId = incidents.get(0).get("id").asText();
        HttpResponse<String> justifyRes = patch("/incidents/" + incidentId + "/justify", """
                {"justification":"Justificante médico validado en prueba","actor":"supervisor-qa"}
                """);
        assertEquals(200, justifyRes.statusCode());
        JsonNode updated = mapper.readTree(justifyRes.body());
        assertEquals("JUSTIFIED", updated.get("status").asText());
        assertEquals("supervisor-qa", updated.get("justifiedBy").asText());

        // Exportación CSV por periodo
        LocalDate today = LocalDate.now();
        HttpResponse<String> csvRes = get("/reports/export?employeeId=emp-oficina-01&from="
                + today.minusDays(4) + "&to=" + today + "&format=csv");
        assertEquals(200, csvRes.statusCode());
        assertTrue(csvRes.body().startsWith("employee_code,employee_name,work_center"));
        assertTrue(csvRes.body().contains("EMP-101"));

        // Filtro por rango de fechas from/to en GET /api/incidents
        HttpResponse<String> filteredIncidents = get("/incidents?from=" + today.minusDays(4) + "&to=" + today);
        assertEquals(200, filteredIncidents.statusCode());
        assertTrue(mapper.readTree(filteredIncidents.body()).size() > 0);

        // Resolver incidencia -> PATCH /api/incidents/{id}/resolve
        HttpResponse<String> resolveRes = patch("/incidents/" + incidentId + "/resolve", """
                {"note":"Cerrada tras verificación de RRHH","actor":"supervisor-qa"}
                """);
        assertEquals(200, resolveRes.statusCode());
        JsonNode resolved = mapper.readTree(resolveRes.body());
        assertEquals("RESOLVED", resolved.get("status").asText());
        assertEquals("Cerrada tras verificación de RRHH", resolved.get("justification").asText());
    }

    @Test
    void scheduleCrudContract_createGetUpdateAndDeleteWorkEndToEnd() throws Exception {
        // 1. Crear horario -> 201
        HttpResponse<String> created = post("/schedules", """
                {
                  "code": "HOR-QA-CRUD",
                  "name": "Horario QA Inicial",
                  "description": "Prueba CRUD",
                  "type": "CONTINUOUS",
                  "workCenter": "OFICINA_CENTRAL",
                  "workingDays": ["MONDAY", "TUESDAY", "WEDNESDAY"],
                  "slots": [
                    {"label": "Jornada QA", "startTime": "09:00", "endTime": "16:00", "crossesMidnight": false}
                  ],
                  "graceMinutes": 10,
                  "actor": "qa-test"
                }
                """);
        assertEquals(201, created.statusCode());
        String scheduleId = mapper.readTree(created.body()).get("id").asText();

        // 2. Obtener detalle por ID -> 200
        HttpResponse<String> fetched = get("/schedules/" + scheduleId);
        assertEquals(200, fetched.statusCode());
        assertEquals("HOR-QA-CRUD", mapper.readTree(fetched.body()).get("code").asText());

        // 3. Actualizar horario -> 200 (PUT)
        HttpResponse<String> updated = put("/schedules/" + scheduleId, """
                {
                  "code": "HOR-QA-CRUD",
                  "name": "Horario QA Actualizado",
                  "description": "Modificado vía PUT",
                  "type": "SPLIT",
                  "workCenter": "RESTAURANTE_ATLANTICO",
                  "workingDays": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY"],
                  "slots": [
                    {"label": "Mañana", "startTime": "10:00", "endTime": "14:00", "crossesMidnight": false},
                    {"label": "Tarde", "startTime": "17:00", "endTime": "21:00", "crossesMidnight": false}
                  ],
                  "graceMinutes": 15,
                  "actor": "qa-test"
                }
                """);
        assertEquals(200, updated.statusCode());
        JsonNode updatedJson = mapper.readTree(updated.body());
        assertEquals("Horario QA Actualizado", updatedJson.get("name").asText());
        assertEquals("SPLIT", updatedJson.get("type").asText());
        assertEquals(15, updatedJson.get("graceMinutes").asInt());
        assertEquals(2, updatedJson.get("slots").size());

        // 4. Eliminar horario -> 204 (DELETE) y confirmar 404 posterior
        HttpResponse<String> deleted = delete("/schedules/" + scheduleId + "?actor=qa-test");
        assertEquals(204, deleted.statusCode());

        HttpResponse<String> afterDelete = get("/schedules/" + scheduleId);
        assertEquals(404, afterDelete.statusCode());
        assertEquals("SCHEDULE_NOT_FOUND", mapper.readTree(afterDelete.body()).get("errorCode").asText());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> patch(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .header("Content-Type", "application/json")
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
