package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.LocalDate;

public record ShiftException(
        String id,
        String employeeId,
        LocalDate date,
        ShiftExceptionType type,
        TimeSlot customSlot,
        String reason
) {
    public ShiftException {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("Shift exception ID is required.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("Employee ID is required.");
        }
        if (date == null) {
            throw new InvalidDataException("Shift exception date is required.");
        }
        if (type == null) {
            throw new InvalidDataException("Shift exception or guard duty type is required.");
        }
        if ((type == ShiftExceptionType.SHIFT_OVERRIDE || type == ShiftExceptionType.GUARD_DUTY) && customSlot == null) {
            throw new InvalidDataException("A shift override or guard duty requires specifying a custom time slot.");
        }
        reason = reason == null ? "" : reason.trim();
    }
}
