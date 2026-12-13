package software.ulpgc.presence.infrastructure.adapter.in.http;

import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.TimeSlot;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.SaveScheduleRequest;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class HttpRequestParser {

    private HttpRequestParser() {
    }

    static LocalDate parseRequiredDate(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException("Debes indicar una fecha válida.");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("La fecha introducida no es válida: " + value + ".");
        }
    }

    static LocalDate parseOptionalDate(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseRequiredDate(value, fieldName);
    }

    static LocalDateTime parseOptionalDateTime(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            if (trimmed.length() == 16) {
                trimmed = trimmed + ":00";
            }
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("La fecha y hora introducidas no son válidas: " + value + ".");
        }
    }

    static LocalTime parseRequiredTime(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException("Debes indicar la hora de inicio y fin.");
        }
        try {
            return LocalTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("La hora introducida no es válida: " + value + ".");
        }
    }

    static <E extends Enum<E>> E parseEnum(String value, Class<E> enumClass, String fieldName, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) {
                throw new InvalidDataException("Falta un dato obligatorio para completar la operación.");
            }
            return null;
        }
        try {
            return Enum.valueOf(enumClass, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("El valor seleccionado no es válido: " + value + ".");
        }
    }

    static Set<DayOfWeek> parseDays(List<String> rawDays) {
        if (rawDays == null || rawDays.isEmpty()) {
            throw new InvalidDataException("Debes marcar al menos un día laborable.");
        }
        Set<DayOfWeek> set = EnumSet.noneOf(DayOfWeek.class);
        for (String day : rawDays) {
            set.add(parseEnum(day, DayOfWeek.class, "workingDays", true));
        }
        return set;
    }

    static TimeSlot parseTimeSlot(SaveScheduleRequest.TimeSlotRequest req) {
        if (req == null) {
            throw new InvalidDataException("El tramo horario no puede estar vacío.");
        }
        return new TimeSlot(
                req.label(),
                parseRequiredTime(req.startTime(), "startTime"),
                parseRequiredTime(req.endTime(), "endTime"),
                req.crossesMidnight()
        );
    }
}
