package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.domain.model.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

    private static final Pattern ISO_LOCAL_DATE_TIME = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2})(?::\\d{2})?");

    public static String ruleAppliedLabel(String rule) {
        if (rule == null || rule.isBlank()) return "-";
        return switch (rule) {
            case "ContinuousScheduleRule" -> "Regla de horario corrido";
            case "SplitScheduleRule" -> "Regla de horario partido";
            case "ShiftGuardScheduleRule" -> "Regla de turnos y guardias";
            case "NoScheduleRule" -> "Sin horario asignado";
            case "HolidayRule" -> "Regla de festivo";
            case "RestDayRule" -> "Día de descanso";
            default -> rule;
        };
    }

    public static String auditActionLabel(String action) {
        if (action == null || action.isBlank()) return "-";
        return switch (action) {
            case "CLOCK_IN" -> "Fichaje de entrada";
            case "CLOCK_OUT" -> "Fichaje de salida";
            case "JUSTIFY_INCIDENT" -> "Justificación de incidencia";
            case "RESOLVE_INCIDENT" -> "Resolución de incidencia";
            case "CREATE_SCHEDULE" -> "Creación de horario";
            case "UPDATE_SCHEDULE" -> "Modificación de horario";
            case "DELETE_SCHEDULE" -> "Eliminación de horario";
            case "ASSIGN_SCHEDULE" -> "Asignación de horario";
            case "CREATE_EMPLOYEE" -> "Alta de empleado";
            case "CREATE_HOLIDAY" -> "Alta de festivo";
            case "DELETE_HOLIDAY" -> "Eliminación de festivo";
            case "REGISTER_GUARD_DUTY" -> "Programación de guardia";
            case "REGISTER_SHIFT_OVERRIDE" -> "Turno puntual";
            case "REGISTER_REST_COMPENSATION" -> "Saliente de guardia";
            case "REGISTER_JUSTIFIED_LEAVE" -> "Permiso / Baja";
            case "DELETE_SHIFT_EXCEPTION" -> "Eliminación de guardia";
            case "SEED_SAMPLE_DATA" -> "Carga inicial de ejemplo";
            default -> humanizeUpperCode(action);
        };
    }

    public static String auditEntityLabel(String entityType) {
        if (entityType == null || entityType.isBlank()) return "-";
        return switch (entityType) {
            case "CLOCK_EVENT" -> "Fichaje";
            case "INCIDENT" -> "Incidencia";
            case "SCHEDULE" -> "Horario";
            case "SCHEDULE_ASSIGNMENT" -> "Asignación";
            case "EMPLOYEE" -> "Empleado";
            case "HOLIDAY" -> "Festivo";
            case "SHIFT_EXCEPTION" -> "Guardia / Excepción";
            case "SYSTEM" -> "Sistema";
            default -> humanizeUpperCode(entityType);
        };
    }

    public static String auditActorLabel(String actor) {
        if (actor == null || actor.isBlank()) return "-";
        return switch (actor) {
            case "system-seeder" -> "Sistema";
            case "admin-horarios" -> "Admin. horarios";
            default -> actor;
        };
    }

    public static String formatAuditDetails(String raw) {
        if (raw == null || raw.isBlank()) return "-";
        String s = ISO_LOCAL_DATE_TIME.matcher(raw).replaceAll("$1 $2");
        s = s.replace("Fichaje IN ", "Fichaje de entrada ")
                .replace("Fichaje OUT ", "Fichaje de salida ")
                .replace(" desde KIOSK", " desde Kiosko")
                .replace(" desde WEB", " desde Web")
                .replace(" desde MOBILE", " desde Móvil")
                .replace(" desde TERMINAL", " desde Terminal")
                .replace("Incidencia LATE_ARRIVAL", "Incidencia de entrada tardía")
                .replace("Incidencia EARLY_DEPARTURE", "Incidencia de salida anticipada")
                .replace("Incidencia MISSING_CLOCK_OUT", "Incidencia de salida pendiente")
                .replace("Incidencia UNSCHEDULED_CLOCK", "Incidencia de fichaje fuera de horario")
                .replace("Incidencia ABSENCE", "Incidencia de ausencia")
                .replace("Incidencia OVERTIME", "Incidencia de horas extra")
                .replace("LATE_ARRIVAL", "Entrada tardía")
                .replace("EARLY_DEPARTURE", "Salida anticipada")
                .replace("MISSING_CLOCK_OUT", "Salida pendiente")
                .replace("UNSCHEDULED_CLOCK", "Fichaje fuera de horario")
                .replace("ABSENCE", "Ausencia")
                .replace("OVERTIME", "Horas extra")
                .replace("(CONTINUOUS)", "(Horario corrido)")
                .replace("(SPLIT)", "(Horario partido)")
                .replace("(SHIFT_GUARD)", "(Turnos y guardias)")
                .replace("GUARD_DUTY", "guardia")
                .replace("SHIFT_OVERRIDE", "turno puntual")
                .replace("REST_COMPENSATION", "saliente de guardia")
                .replace("JUSTIFIED_LEAVE", "permiso / baja")
                .replace("OFICINA_CENTRAL", "Oficina Central")
                .replace("RESTAURANTE_ATLANTICO", "Restaurante Atlántico")
                .replace("HOSPITAL_INSULAR", "Hospital Insular")
                .replace("para centro ALL", "para todos los centros");

        // Convierte posibles códigos de centro personalizados en MAYÚSCULAS_CON_GUION (ej. RESTAURANTE_NORTE)
        Matcher m = Pattern.compile("\\b([A-Z]{2,}(?:_[A-Z0-9]{2,})+)\\b").matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(humanizeUpperCode(m.group(1))));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String humanizeUpperCode(String code) {
        String[] parts = code.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return sb.isEmpty() ? code : sb.toString();
    }

    public static String formatInstant(Instant instant) {
        return instant != null ? INSTANT_FMT.format(instant) : "-";
    }
}
