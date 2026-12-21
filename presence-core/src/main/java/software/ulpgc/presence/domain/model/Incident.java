package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.Instant;
import java.time.LocalDate;

public record Incident(
        String id,
        String employeeId,
        LocalDate date,
        IncidentType type,
        IncidentStatus status,
        String description,
        long deviationMinutes,
        String justification,
        String justifiedBy,
        Instant justifiedAt,
        Instant createdAt
) {
    public Incident {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("Incident ID is required.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("Employee ID is required.");
        }
        if (date == null) {
            throw new InvalidDataException("Incident date is required.");
        }
        if (type == null) {
            throw new InvalidDataException("Incident type is required.");
        }
        if (status == null) {
            status = IncidentStatus.OPEN;
        }
        description = description == null ? "" : description.trim();
        justification = justification == null ? "" : justification.trim();
        justifiedBy = justifiedBy == null ? "" : justifiedBy.trim();
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Incident justify(String reason, String actor, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidDataException("Justification reason is required.");
        }
        String reviewer = (actor == null || actor.isBlank()) ? "supervisor" : actor.trim();
        return new Incident(
                id, employeeId, date, type, IncidentStatus.JUSTIFIED,
                description, deviationMinutes, reason.trim(), reviewer, now, createdAt
        );
    }

    public Incident resolve(String note, String actor, Instant now) {
        String reviewer = (actor == null || actor.isBlank()) ? "supervisor" : actor.trim();
        String finalNote = (note == null || note.isBlank()) ? justification : note.trim();
        return new Incident(
                id, employeeId, date, type, IncidentStatus.RESOLVED,
                description, deviationMinutes, finalNote, reviewer, now, createdAt
        );
    }
}
