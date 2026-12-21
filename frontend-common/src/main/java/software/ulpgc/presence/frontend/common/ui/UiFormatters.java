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
            case CONTINUOUS -> "Continuous shift";
            case SPLIT -> "Split shift";
            case SHIFT_GUARD -> "Shifts & guards";
        };
    }

    public static String presenceStatusLabel(PresenceStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case PRESENT -> "Present";
            case ON_GUARD -> "On guard";
            case COMPLETED -> "Completed";
            case LATE -> "Late";
            case EARLY_DEPARTURE -> "Early departure";
            case PENDING_CLOCK_OUT -> "Pending clock-out";
            case ABSENT -> "Absent";
            case INCIDENT -> "Incident";
            case REST_DAY -> "Rest day";
            case HOLIDAY -> "Holiday";
            case EXCUSED_LEAVE -> "Excused leave";
            case NO_SCHEDULE -> "No schedule";
        };
    }

    public static String incidentTypeLabel(IncidentType type) {
        if (type == null) return "-";
        return switch (type) {
            case LATE_ARRIVAL -> "Late arrival";
            case EARLY_DEPARTURE -> "Early departure";
            case MISSING_CLOCK_OUT -> "Missing clock-out";
            case ABSENCE -> "Absence";
            case OVERTIME -> "Overtime";
            case UNSCHEDULED_CLOCK -> "Unscheduled clock";
        };
    }

    public static String incidentStatusLabel(IncidentStatus status) {
        if (status == null) return "-";
        return switch (status) {
            case OPEN -> "Open";
            case JUSTIFIED -> "Justified";
            case RESOLVED -> "Resolved";
        };
    }

    public static String exceptionTypeLabel(ShiftExceptionType type) {
        if (type == null) return "-";
        return switch (type) {
            case GUARD_DUTY -> "On-call guard";
            case SHIFT_OVERRIDE -> "Shift override";
            case REST_COMPENSATION -> "Post-guard rest";
            case JUSTIFIED_LEAVE -> "Excused leave";
        };
    }

    public static String clockEventTypeLabel(ClockEventType type) {
        if (type == null) return "-";
        return type == ClockEventType.IN ? "Clock In" : "Clock Out";
    }

    public static String clockOriginLabel(ClockOrigin origin) {
        if (origin == null) return "-";
        return switch (origin) {
            case KIOSK -> "Kiosk";
            case WEB -> "Web";
            case MOBILE -> "Mobile";
            case TERMINAL -> "Terminal";
        };
    }

    public static String workCenterLabel(String center) {
        if (center == null || center.isBlank()) return "-";
        return switch (center) {
            case "ALL" -> "All centers";
            case "CENTRAL_OFFICE" -> "Central Office";
            case "ATLANTIC_RESTAURANT" -> "Atlantic Restaurant";
            case "INSULAR_HOSPITAL" -> "Insular Hospital";
            default -> center.matches("[A-Z0-9_]+") ? humanizeUpperCode(center) : center;
        };
    }

    public static String dayShortLabel(DayOfWeek day) {
        if (day == null) return "";
        return switch (day) {
            case MONDAY -> "Mon";
            case TUESDAY -> "Tue";
            case WEDNESDAY -> "Wed";
            case THURSDAY -> "Thu";
            case FRIDAY -> "Fri";
            case SATURDAY -> "Sat";
            case SUNDAY -> "Sun";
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
        if (slots == null || slots.isEmpty()) return "No slots";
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
            case "ContinuousScheduleRule" -> "Continuous shift rule";
            case "SplitScheduleRule" -> "Split shift rule";
            case "ShiftGuardScheduleRule" -> "Shifts & guards rule";
            case "NoScheduleRule" -> "No schedule assigned";
            case "HolidayRule" -> "Holiday rule";
            case "RestDayRule" -> "Rest day";
            default -> rule;
        };
    }

    public static String auditActionLabel(String action) {
        if (action == null || action.isBlank()) return "-";
        return switch (action) {
            case "CLOCK_IN" -> "Clock-in recorded";
            case "CLOCK_OUT" -> "Clock-out recorded";
            case "JUSTIFY_INCIDENT" -> "Incident justified";
            case "RESOLVE_INCIDENT" -> "Incident resolved";
            case "CREATE_SCHEDULE" -> "Schedule created";
            case "UPDATE_SCHEDULE" -> "Schedule updated";
            case "DELETE_SCHEDULE" -> "Schedule deleted";
            case "ASSIGN_SCHEDULE" -> "Schedule assigned";
            case "CREATE_EMPLOYEE" -> "Employee created";
            case "CREATE_HOLIDAY" -> "Holiday created";
            case "DELETE_HOLIDAY" -> "Holiday deleted";
            case "REGISTER_GUARD_DUTY" -> "On-call guard scheduled";
            case "REGISTER_SHIFT_OVERRIDE" -> "Shift override scheduled";
            case "REGISTER_REST_COMPENSATION" -> "Post-guard rest scheduled";
            case "REGISTER_JUSTIFIED_LEAVE" -> "Excused leave registered";
            case "DELETE_SHIFT_EXCEPTION" -> "Shift exception deleted";
            case "SEED_SAMPLE_DATA" -> "Sample data seeded";
            default -> humanizeUpperCode(action);
        };
    }

    public static String auditEntityLabel(String entityType) {
        if (entityType == null || entityType.isBlank()) return "-";
        return switch (entityType) {
            case "CLOCK_EVENT" -> "Clock event";
            case "INCIDENT" -> "Incident";
            case "SCHEDULE" -> "Schedule";
            case "SCHEDULE_ASSIGNMENT" -> "Assignment";
            case "EMPLOYEE" -> "Employee";
            case "HOLIDAY" -> "Holiday";
            case "SHIFT_EXCEPTION" -> "Shift exception";
            case "SYSTEM" -> "System";
            default -> humanizeUpperCode(entityType);
        };
    }

    public static String auditActorLabel(String actor) {
        if (actor == null || actor.isBlank()) return "-";
        return switch (actor) {
            case "system-seeder" -> "System";
            case "schedules-admin", "admin-schedules" -> "Schedules Admin";
            case "supervisor" -> "Supervisor";
            case "admin" -> "Admin";
            default -> actor;
        };
    }

    public static String formatAuditDetails(String raw) {
        if (raw == null || raw.isBlank()) return "-";
        String s = ISO_LOCAL_DATE_TIME.matcher(raw).replaceAll("$1 $2");
        s = s.replace("Clock IN ", "Clock In ")
                .replace("Clock OUT ", "Clock Out ")
                .replace(" from KIOSK", " from Kiosk")
                .replace(" from WEB", " from Web")
                .replace(" from MOBILE", " from Mobile")
                .replace(" from TERMINAL", " from Terminal")
                .replace("Incident LATE_ARRIVAL", "Late arrival incident")
                .replace("Incident EARLY_DEPARTURE", "Early departure incident")
                .replace("Incident MISSING_CLOCK_OUT", "Missing clock-out incident")
                .replace("Incident UNSCHEDULED_CLOCK", "Unscheduled clock incident")
                .replace("Incident ABSENCE", "Absence incident")
                .replace("Incident OVERTIME", "Overtime incident")
                .replace("LATE_ARRIVAL", "Late arrival")
                .replace("EARLY_DEPARTURE", "Early departure")
                .replace("MISSING_CLOCK_OUT", "Missing clock-out")
                .replace("UNSCHEDULED_CLOCK", "Unscheduled clock")
                .replace("ABSENCE", "Absence")
                .replace("OVERTIME", "Overtime")
                .replace("(CONTINUOUS)", "(Continuous shift)")
                .replace("(SPLIT)", "(Split shift)")
                .replace("(SHIFT_GUARD)", "(Shifts & guards)")
                .replace("GUARD_DUTY", "on-call guard")
                .replace("SHIFT_OVERRIDE", "shift override")
                .replace("REST_COMPENSATION", "post-guard rest")
                .replace("JUSTIFIED_LEAVE", "excused leave")
                .replace("CENTRAL_OFFICE", "Central Office")
                .replace("ATLANTIC_RESTAURANT", "Atlantic Restaurant")
                .replace("INSULAR_HOSPITAL", "Insular Hospital")
                .replace("for center ALL", "for all centers");

        // Humanize any custom UPPER_SNAKE_CASE center or domain codes (e.g. NORTH_BRANCH)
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
