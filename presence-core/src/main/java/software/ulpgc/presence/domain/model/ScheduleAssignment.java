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
            throw new InvalidDataException("Schedule assignment ID is required.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("Employee ID is required.");
        }
        if (scheduleId == null || scheduleId.isBlank()) {
            throw new InvalidDataException("Schedule ID is required.");
        }
        if (startDate == null || endDate == null) {
            throw new InvalidDataException("Assignment start and end dates are required.");
        }
        if (endDate.isBefore(startDate)) {
            throw new DateOutOfPeriodException("End date (" + endDate + ") cannot be earlier than start date (" + startDate + ").");
        }
        notes = notes == null ? "" : notes.trim();
    }

    public boolean covers(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
