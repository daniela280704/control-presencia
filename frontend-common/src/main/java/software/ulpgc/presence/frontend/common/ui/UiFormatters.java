package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.domain.model.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class UiFormatters {

    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final DateTimeFormatter INSTANT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private UiFormatters() {
    }

    public static String scheduleTypeLabel(ScheduleType type) {
        if (type == null) return "-";
        return switch (type) {
            case CONTINUOUS -> "Horario corrido";
            case SPLIT -> "Horario partido";
            case SHIFT_GUARD -> "Turnos y guardias";
        };
    }

    public static String presenceStatusLabel(PresenceStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case PRESENT -> "Presente";
            case ON_GUARD -> "En guardia";
            case COMPLETED -> "Completado";
            case LATE -> "Retraso";
            case EARLY_DEPARTURE -> "Salida anticipada";
            case PENDING_CLOCK_OUT -> "Salida pendiente";
            case ABSENT -> "Ausente";
            case INCIDENT -> "Incidencia";
            case REST_DAY -> "Descanso";
            case HOLIDAY -> "Festivo";
            case EXCUSED_LEAVE -> "Permiso justificado";
            case NO_SCHEDULE -> "Sin horario";
        };
    }

    public static String incidentTypeLabel(IncidentType type) {
        if (type == null) return "-";
        return switch (type) {
            case LATE_ARRIVAL -> "Entrada tardía";
            case EARLY_DEPARTURE -> "Salida anticipada";
            case MISSING_CLOCK_OUT -> "Salida pendiente";
            case ABSENCE -> "Ausencia";
            case OVERTIME -> "Horas extra";
            case UNSCHEDULED_CLOCK -> "Fichaje fuera de horario";
        };
    }

    public static String incidentStatusLabel(IncidentStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case OPEN -> "Abierta";
            case JUSTIFIED -> "Justificada";
            case RESOLVED -> "Resuelta";
        };
    }

    public static String exceptionTypeLabel(ShiftExceptionType type) {
        if (type == null) return "-";
        return switch (type) {
            case GUARD_DUTY -> "Guardia";
            case SHIFT_OVERRIDE -> "Turno puntual";
            case REST_COMPENSATION -> "Saliente guardia";
            case JUSTIFIED_LEAVE -> "Permiso / Baja";
        };
    }

    public static String clockEventTypeLabel(ClockEventType type) {
        if (type == null) return "-";
        return type == ClockEventType.IN ? "Entrada" : "Salida";
    }

    public static String clockOriginLabel(ClockOrigin origin) {
        if (origin == null) return "-";
        return switch (origin) {
            case KIOSK -> "Kiosko";
            case WEB -> "Web";
            case MOBILE -> "Móvil";
            case TERMINAL -> "Terminal";
        };
    }

    public static String workCenterLabel(String center) {
        if (center == null || center.isBlank()) return "-";
        return switch (center) {
            case "ALL" -> "Todos los centros";
            case "OFICINA_CENTRAL" -> "Oficina Central";
            case "RESTAURANTE_ATLANTICO" -> "Restaurante Atlántico";
            case "HOSPITAL_INSULAR" -> "Hospital Insular";
            default -> center;
        };
    }

    public static String dayShortLabel(DayOfWeek day) {
        if (day == null) return "";
        return switch (day) {
            case MONDAY -> "Lun";
            case TUESDAY -> "Mar";
            case WEDNESDAY -> "Mié";
            case THURSDAY -> "Jue";
            case FRIDAY -> "Vie";
            case SATURDAY -> "Sáb";
            case SUNDAY -> "Dom";
        };
    }

    public static String formatDays(Set<DayOfWeek> days) {
        if (days == null || days.isEmpty()) return "-";
        return days.stream()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .map(UiFormatters::dayShortLabel)
                .collect(Collectors.joining(", "));
    }

    public static String formatSlots(List<TimeSlot> slots) {
        if (slots == null || slots.isEmpty()) return "Sin tramos";
        return slots.stream()
                .map(s -> s.label() + " (" + s.startTime().format(TIME_FMT) + "–" + s.endTime().format(TIME_FMT)
                        + (s.crossesMidnight() ? " +1d" : "") + ")")
                .collect(Collectors.joining("  |  "));
    }

    public static String formatMinutes(long minutes) {
        long abs = Math.abs(minutes);
        long h = abs / 60;
        long m = abs % 60;
        return String.format("%dh %02dm", h, m);
    }

    public static String formatDeviation(long minutes) {
        if (minutes == 0) return "0h 00m";
        return (minutes > 0 ? "+" : "-") + formatMinutes(minutes);
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt != null ? dt.format(DATE_TIME_FMT) : "-";
    }

    public static String formatTime(LocalDateTime dt) {
        return dt != null ? dt.format(TIME_FMT) : "-";
    }

    public static String formatInstant(Instant instant) {
        return instant != null ? INSTANT_FMT.format(instant) : "-";
    }
}
