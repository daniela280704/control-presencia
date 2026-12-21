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
            throw new InvalidDataException("Clock event ID is required.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("Employee ID is required.");
        }
        if (timestamp == null) {
            throw new InvalidDataException("Clock event timestamp is required.");
        }
        if (type == null) {
            throw new InvalidDataException("Clock event type (IN/OUT) is required.");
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
