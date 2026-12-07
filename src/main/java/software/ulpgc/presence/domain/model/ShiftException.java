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
            throw new InvalidDataException("El identificador de la excepción es obligatorio.");
        }
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("El identificador del empleado es obligatorio.");
        }
        if (date == null) {
            throw new InvalidDataException("La fecha de la excepción es obligatoria.");
        }
        if (type == null) {
            throw new InvalidDataException("El tipo de excepción o guardia es obligatorio.");
        }
        if ((type == ShiftExceptionType.SHIFT_OVERRIDE || type == ShiftExceptionType.GUARD_DUTY) && customSlot == null) {
            throw new InvalidDataException("Un cambio de turno o guardia requiere indicar el tramo horario específico.");
        }
        reason = reason == null ? "" : reason.trim();
    }
}
