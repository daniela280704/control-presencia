package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.DateOutOfPeriodException;
import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.LocalDate;

public record ScheduleAssignment(
        String id,
        String employeeId,
        String scheduleId,
        LocalDate startDate,
        LocalDate endDate,
        String notes
) {
    public ScheduleAssignment {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("El identificador de la asignación es obligatorio.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("El identificador del empleado es obligatorio.");
        }
        if (scheduleId == null || scheduleId.isBlank()) {
            throw new InvalidDataException("El identificador del horario es obligatorio.");
        }
        if (startDate == null || endDate == null) {
            throw new InvalidDataException("Las fechas de inicio y fin de asignación son obligatorias.");
        }
        if (endDate.isBefore(startDate)) {
            throw new DateOutOfPeriodException("La fecha de fin (" + endDate + ") no puede ser anterior a la de inicio (" + startDate + ").");
        }
        notes = notes == null ? "" : notes.trim();
    }

    public boolean covers(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
