package software.ulpgc.presence.domain.model;

import software.ulpgc.presence.domain.exception.InvalidDataException;

import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public record Schedule(
        String id,
        String code,
        String name,
        String description,
        ScheduleType type,
        String workCenter,
        Set<DayOfWeek> workingDays,
        List<TimeSlot> slots,
        int graceMinutes,
        boolean active
) {
    public Schedule {
        if (id == null || id.isBlank()) {
            throw new InvalidDataException("Schedule ID is required.");
        }
        if (code == null || code.isBlank()) {
            throw new InvalidDataException("Schedule code is required.");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Schedule name is required.");
        }
        if (type == null) {
            throw new InvalidDataException("Schedule type is required.");
        }
        if (workCenter == null || workCenter.isBlank()) {
            throw new InvalidDataException("Schedule work center is required.");
        }
        if (workingDays == null || workingDays.isEmpty()) {
            throw new InvalidDataException("Schedule must define at least one working day.");
        }
        if (slots == null || slots.isEmpty()) {
            throw new InvalidDataException("Schedule must define at least one time slot.");
        }
        if (graceMinutes < 0 || graceMinutes > 120) {
            throw new InvalidDataException("Grace period must be between 0 and 120 minutes.");
        }

        slots = List.copyOf(slots);
        workingDays = Set.copyOf(workingDays);
        description = description == null ? "" : description.trim();

        validateByType(type, slots);
    }

    private static void validateByType(ScheduleType type, List<TimeSlot> slots) {
        switch (type) {
            case CONTINUOUS -> {
                if (slots.size() != 1) {
                    throw new InvalidDataException("A continuous schedule must have exactly 1 time slot.");
                }
                if (slots.get(0).crossesMidnight()) {
                    throw new InvalidDataException("A continuous schedule cannot cross midnight; choose Shifts & Guards for overnight shifts.");
                }
            }
            case SPLIT -> {
                if (slots.size() < 2) {
                    throw new InvalidDataException("A split schedule must have at least 2 time slots (e.g., morning and evening).");
                }
                List<TimeSlot> sorted = slots.stream()
                        .sorted(Comparator.comparing(TimeSlot::startTime))
                        .toList();
                for (int i = 0; i < sorted.size(); i++) {
                    if (sorted.get(i).crossesMidnight()) {
                        throw new InvalidDataException("Split schedule time slots must start and end on the same day.");
                    }
                    if (i > 0 && !sorted.get(i).startTime().isAfter(sorted.get(i - 1).endTime())) {
                        throw new InvalidDataException("Split schedule time slots cannot overlap.");
                    }
                }
            }
            case SHIFT_GUARD -> {
                if (slots.isEmpty()) {
                    throw new InvalidDataException("A shifts & guards schedule requires at least 1 base time slot.");
                }
            }
        }
    }

    public boolean isWorkingDay(DayOfWeek dayOfWeek) {
        return workingDays.contains(dayOfWeek);
    }

    public long defaultDailyExpectedMinutes() {
        if (type == ScheduleType.SHIFT_GUARD) {
            return slots.get(0).durationMinutes();
        }
        return slots.stream().mapToLong(TimeSlot::durationMinutes).sum();
    }
}
