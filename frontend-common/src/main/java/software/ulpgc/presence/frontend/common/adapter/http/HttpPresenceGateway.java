package software.ulpgc.presence.frontend.common.adapter.http;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.frontend.common.port.ApiContractException;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.*;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Patrón Adapter (IS2 - Tema 12): implementa el puerto sustituible PresenceGateway
 * traduciendo las llamadas de la interfaz a peticiones HTTP + JSON sobre java.net.http.HttpClient.
 */
public class HttpPresenceGateway implements PresenceGateway {

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public HttpPresenceGateway(String baseUrl) {
        this(baseUrl, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    public HttpPresenceGateway(String baseUrl, HttpClient httpClient) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.httpClient = httpClient;
        this.mapper = createObjectMapper();
    }

    private static ObjectMapper createObjectMapper() {
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        om.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return om;
    }

    @Override
    public String baseUrl() {
        return baseUrl;
    }

    @Override
    public HealthStatus checkHealth() {
        return sendJson("GET", "/health", null, new TypeReference<>() {});
    }

    @Override
    public List<Employee> listEmployees() {
        return sendJson("GET", "/employees", null, new TypeReference<>() {});
    }

    @Override
    public Employee createEmployee(CreateEmployeePayload payload) {
        return sendJson("POST", "/employees", payload, new TypeReference<>() {});
    }

    @Override
    public ClockRegistrationResponse registerClockEvent(RegisterClockPayload payload) {
        return sendJson("POST", "/clock-events", payload, new TypeReference<>() {});
    }

    @Override
    public List<ClockEvent> listClockEvents(String employeeId, LocalDate from, LocalDate to, Integer limit) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        if (from != null) query.put("from", from.toString());
        if (to != null) query.put("to", to.toString());
        if (limit != null) query.put("limit", String.valueOf(limit));
        return sendJson("GET", "/clock-events" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public List<DailyAttendanceSummary> getCurrentPresenceBoard(LocalDate date) {
        Map<String, String> query = new LinkedHashMap<>();
        if (date != null) query.put("date", date.toString());
        return sendJson("GET", "/attendance/current" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public DailyAttendanceSummary getDailySummary(String employeeId, LocalDate date) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        if (date != null) query.put("date", date.toString());
        return sendJson("GET", "/attendance/daily" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public PeriodAttendanceReport getPeriodReport(String employeeId, LocalDate from, LocalDate to) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        if (from != null) query.put("from", from.toString());
        if (to != null) query.put("to", to.toString());
        return sendJson("GET", "/attendance/period" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public String exportReport(String employeeId, LocalDate from, LocalDate to, String format) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        if (from != null) query.put("from", from.toString());
        if (to != null) query.put("to", to.toString());
        putIfPresent(query, "format", format != null ? format : "csv");
        return sendRaw("GET", "/reports/export" + buildQueryString(query), null);
    }

    @Override
    public List<Schedule> listSchedules() {
        return sendJson("GET", "/schedules", null, new TypeReference<>() {});
    }

    @Override
    public Schedule getSchedule(String id) {
        return sendJson("GET", "/schedules/" + encode(id), null, new TypeReference<>() {});
    }

    @Override
    public Schedule createSchedule(SaveSchedulePayload payload) {
        return sendJson("POST", "/schedules", payload, new TypeReference<>() {});
    }

    @Override
    public Schedule updateSchedule(String id, SaveSchedulePayload payload) {
        return sendJson("PUT", "/schedules/" + encode(id), payload, new TypeReference<>() {});
    }

    @Override
    public void deleteSchedule(String id, String actor) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "actor", actor != null ? actor : "admin");
        sendRaw("DELETE", "/schedules/" + encode(id) + buildQueryString(query), null);
    }

    @Override
    public List<ScheduleAssignment> listAssignments(String employeeId) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        return sendJson("GET", "/assignments" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public ScheduleAssignment assignSchedule(AssignSchedulePayload payload) {
        return sendJson("POST", "/assignments", payload, new TypeReference<>() {});
    }

    @Override
    public List<ShiftException> listShiftExceptions(String employeeId) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        return sendJson("GET", "/shift-exceptions" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public ShiftException registerShiftException(ShiftExceptionPayload payload) {
        return sendJson("POST", "/shift-exceptions", payload, new TypeReference<>() {});
    }

    @Override
    public void deleteShiftException(String id, String actor) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "actor", actor != null ? actor : "admin");
        sendRaw("DELETE", "/shift-exceptions/" + encode(id) + buildQueryString(query), null);
    }

    @Override
    public List<Incident> listIncidents(
            String employeeId,
            LocalDate from,
            LocalDate to,
            IncidentType type,
            IncidentStatus status
    ) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "employeeId", employeeId);
        if (from != null) query.put("from", from.toString());
        if (to != null) query.put("to", to.toString());
        if (type != null) query.put("type", type.name());
        if (status != null) query.put("status", status.name());
        return sendJson("GET", "/incidents" + buildQueryString(query), null, new TypeReference<>() {});
    }

    @Override
    public Incident justifyIncident(String id, String justification, String actor) {
        Map<String, String> body = Map.of(
                "justification", justification != null ? justification : "",
                "actor", actor != null && !actor.isBlank() ? actor : "supervisor"
        );
        return sendJson("PATCH", "/incidents/" + encode(id) + "/justify", body, new TypeReference<>() {});
    }

    @Override
    public Incident resolveIncident(String id, String note, String actor) {
        Map<String, String> body = Map.of(
                "note", note != null ? note : "",
                "actor", actor != null && !actor.isBlank() ? actor : "supervisor"
        );
        return sendJson("PATCH", "/incidents/" + encode(id) + "/resolve", body, new TypeReference<>() {});
    }

    @Override
    public List<Holiday> listHolidays() {
        return sendJson("GET", "/holidays", null, new TypeReference<>() {});
    }

    @Override
    public Holiday createHoliday(CreateHolidayPayload payload) {
        return sendJson("POST", "/holidays", payload, new TypeReference<>() {});
    }

    @Override
    public void deleteHoliday(String id, String actor) {
        Map<String, String> query = new LinkedHashMap<>();
        putIfPresent(query, "actor", actor != null ? actor : "admin");
        sendRaw("DELETE", "/holidays/" + encode(id) + buildQueryString(query), null);
    }

    @Override
    public List<AuditEntry> listAuditLogs(int limit) {
        return sendJson("GET", "/audit-logs?limit=" + limit, null, new TypeReference<>() {});
    }

    private <T> T sendJson(String method, String path, Object body, TypeReference<T> responseType) {
        String raw = sendRaw(method, path, body);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(raw, responseType);
        } catch (IOException e) {
            throw new ApiContractException(500, "DESERIALIZATION_ERROR",
                    "Error interpretando respuesta JSON del backend: " + e.getMessage(), path, "");
        }
    }

    private String sendRaw(String method, String path, Object body) {
        URI uri = URI.create(baseUrl + path);
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json, text/csv, text/plain");

        if (body != null) {
            try {
                String json = mapper.writeValueAsString(body);
                builder.header("Content-Type", "application/json; charset=UTF-8");
                builder.method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new ApiContractException(400, "SERIALIZATION_ERROR",
                        "Error serializando petición JSON: " + e.getMessage(), path, "");
            }
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiContractException(0, "REQUEST_INTERRUPTED",
                    "Petición interrumpida al conectar con " + baseUrl, path, "");
        } catch (IOException e) {
            throw new ApiContractException(0, "BACKEND_UNREACHABLE",
                    "No se pudo conectar con el backend en " + baseUrl + ". Comprueba que ApplicationMain esté arrancado.",
                    path, "");
        }

        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return status == 204 ? "" : response.body();
        }
        throw parseApiError(status, path, response.body());
    }

    private ApiContractException parseApiError(int status, String path, String body) {
        if (body != null && !body.isBlank()) {
            try {
                JsonNode node = mapper.readTree(body);
                if (node.isObject() && (node.has("errorCode") || node.has("message"))) {
                    return new ApiContractException(
                            node.path("status").asInt(status),
                            node.path("errorCode").asText("HTTP_ERROR"),
                            node.path("message").asText("Error HTTP " + status),
                            node.path("path").asText(path),
                            node.path("timestamp").asText("")
                    );
                }
            } catch (IOException ignored) {
            }
        }
        return new ApiContractException(status, "HTTP_ERROR",
                body != null && !body.isBlank() ? body : "Error HTTP " + status, path, "");
    }

    private static void putIfPresent(Map<String, String> query, String key, String value) {
        if (value != null && !value.isBlank()) {
            query.put(key, value.trim());
        }
    }

    private static String buildQueryString(Map<String, String> params) {
        if (params.isEmpty()) {
            return "";
        }
        return "?" + params.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
