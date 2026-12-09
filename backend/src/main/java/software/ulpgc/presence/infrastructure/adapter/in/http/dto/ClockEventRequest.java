package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record ClockEventRequest(
        String employeeId,
        String type,
        String timestamp,
        String origin,
        String notes
) {
}
