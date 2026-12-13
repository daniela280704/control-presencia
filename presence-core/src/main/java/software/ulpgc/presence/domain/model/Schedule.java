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
            throw new InvalidDataException("El identificador del horario es obligatorio.");
        }
        if (code == null || code.isBlank()) {
            throw new InvalidDataException("El código del horario es obligatorio.");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("El nombre del horario es obligatorio.");
        }
        if (type == null) {
            throw new InvalidDataException("El tipo de horario es obligatorio.");
        }
        if (workCenter == null || workCenter.isBlank()) {
            throw new InvalidDataException("El centro de trabajo del horario es obligatorio.");
        }
        if (workingDays == null || workingDays.isEmpty()) {
            throw new InvalidDataException("El horario debe definir al menos un día laborable.");
        }
        if (slots == null || slots.isEmpty()) {
            throw new InvalidDataException("El horario debe definir al menos un tramo horario.");
        }
        if (graceMinutes < 0 || graceMinutes > 120) {
            throw new InvalidDataException("El margen de cortesía debe estar entre 0 y 120 minutos.");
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
                    throw new InvalidDataException("Un horario corrido debe tener exactamente 1 tramo horario.");
                }
                if (slots.get(0).crossesMidnight()) {
                    throw new InvalidDataException("Un horario corrido no puede cruzar la medianoche; elige Turnos y guardias para turnos nocturnos.");
                }
            }
            case SPLIT -> {
                if (slots.size() < 2) {
                    throw new InvalidDataException("Un horario partido debe tener al menos 2 tramos horarios (p. ej. mañana y tarde).");
                }
                List<TimeSlot> sorted = slots.stream()
                        .sorted(Comparator.comparing(TimeSlot::startTime))
                        .toList();
                for (int i = 0; i < sorted.size(); i++) {
                    if (sorted.get(i).crossesMidnight()) {
                        throw new InvalidDataException("Los tramos de un horario partido deben empezar y terminar en el mismo día.");
                    }
                    if (i > 0 && !sorted.get(i).startTime().isAfter(sorted.get(i - 1).endTime())) {
                        throw new InvalidDataException("Los tramos de un horario partido no pueden solaparse.");
                    }
                }
            }
            case SHIFT_GUARD -> {
                if (slots.isEmpty()) {
                    throw new InvalidDataException("Un horario de turnos o guardias requiere al menos 1 tramo base.");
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
