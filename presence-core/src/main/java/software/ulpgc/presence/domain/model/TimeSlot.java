package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record TimeSlot(
        String label,
        LocalTime startTime,
        LocalTime endTime,
        boolean crossesMidnight
) {
    public TimeSlot {
        if (label == null || label.isBlank()) {
            throw new InvalidDataException("Time slot label is required.");
        }
        if (startTime == null || endTime == null) {
            throw new InvalidDataException("Time slot start and end times are required.");
        }
        if (!crossesMidnight && !endTime.isAfter(startTime)) {
            throw new InvalidDataException(
                    "For a same-day time slot, end time (" + endTime + ") must be after start time (" + startTime + ").");
        }
    }

    public long durationMinutes() {
        if (crossesMidnight) {
            LocalDateTime start = LocalDateTime.of(LocalDate.of(2026, 1, 1), startTime);
            LocalDateTime end = LocalDateTime.of(LocalDate.of(2026, 1, 2), endTime);
            return Duration.between(start, end).toMinutes();
        }
        return Duration.between(startTime, endTime).toMinutes();
    }

    public LocalDateTime startOn(LocalDate date) {
        return LocalDateTime.of(date, startTime);
    }

    public LocalDateTime endOn(LocalDate date) {
        return crossesMidnight
                ? LocalDateTime.of(date.plusDays(1), endTime)
                : LocalDateTime.of(date, endTime);
    }
}
