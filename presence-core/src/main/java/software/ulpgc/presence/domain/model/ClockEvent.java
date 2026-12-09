package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.Instant;
import java.time.LocalDateTime;

public record ClockEvent(
        String id,
        String employeeId,
        LocalDateTime timestamp,
        ClockEventType type,
        ClockOrigin origin,
        String workCenter,
        String notes,
        Instant recordedAt
) {
    public ClockEvent {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("El identificador del fichaje es obligatorio.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("El identificador del empleado es obligatorio.");
        }
        if (timestamp == null) {
            throw new InvalidDataException("La fecha y hora del fichaje son obligatorias.");
        }
        if (type == null) {
            throw new InvalidDataException("El tipo de evento (IN/OUT) es obligatorio.");
        }
        if (origin == null) {
            origin = ClockOrigin.WEB;
        }
        workCenter = workCenter == null ? "" : workCenter.trim();
        notes = notes == null ? "" : notes.trim();
        if (recordedAt == null) {
            recordedAt = Instant.now();
        }
    }
}
