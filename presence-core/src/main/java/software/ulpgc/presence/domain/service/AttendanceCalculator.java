package software.ulpgc.presence.domain.service;

import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.domain.rule.RuleEvaluationResult;
import software.ulpgc.presence.domain.rule.ScheduleEvaluationContext;
import software.ulpgc.presence.domain.rule.ScheduleEvaluationRule;
import software.ulpgc.presence.domain.rule.ScheduleRuleRegistry;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pure domain service responsible for evaluating daily and period attendance compliance
 * by combining assigned schedules, explicit evaluation rules, shift exceptions/guards,
 * holidays, clock events, and justified incidents.
 */
public class AttendanceCalculator {

    private final ScheduleRuleRegistry ruleRegistry;

    public AttendanceCalculator(ScheduleRuleRegistry ruleRegistry) {
        this.ruleRegistry = ruleRegistry;
    }

    public DailyAttendanceSummary evaluateDay(
            Employee employee,
            LocalDate date,
            Schedule schedule,
            ShiftException exception,
            Holiday holiday,
            List<ClockEvent> rawDayEvents,
            List<ClockEvent> previousDayEvents,
            List<ClockEvent> nextDayEvents,
            List<Incident> persistedIncidents,
            LocalDateTime evaluationNow
    ) {
        List<ClockEvent> dayEvents = filterOutOvernightClosingEvent(rawDayEvents, previousDayEvents);

        if (schedule == null && exception == null) {
            return new DailyAttendanceSummary(
                    employee.id(), employee.code(), employee.fullName(), employee.workCenter(),
                    date, null, null, null,
                    PresenceStatus.NO_SCHEDULE,
                    List.of(), dayEvents, List.of(),
                    0, 0, 0, 0, 0,
                    false, false, false,
                    persistedIncidents,
                    "NoSchedule",
                    "Employee has no schedule assigned for this date."
            );
        }

        if (exception != null && exception.type() == ShiftExceptionType.JUSTIFIED_LEAVE) {
            return new DailyAttendanceSummary(
                    employee.id(), employee.code(), employee.fullName(), employee.workCenter(),
                    date,
                    schedule != null ? schedule.id() : null,
                    schedule != null ? schedule.name() : null,
                    schedule != null ? schedule.type() : null,
                    PresenceStatus.EXCUSED_LEAVE,
                    List.of(), dayEvents, List.of(),
                    0, 0, 0, 0, 0,
                    false, false, false,
                    persistedIncidents,
                    "Exception:JustifiedLeave",
                    "Excused leave or justified absence: " + exception.reason()
            );
        }

        if (exception != null && exception.type() == ShiftExceptionType.REST_COMPENSATION) {
            return new DailyAttendanceSummary(
                    employee.id(), employee.code(), employee.fullName(), employee.workCenter(),
                    date,
                    schedule != null ? schedule.id() : null,
                    schedule != null ? schedule.name() : null,
                    schedule != null ? schedule.type() : null,
                    PresenceStatus.REST_DAY,
                    List.of(), dayEvents, List.of(),
                    0, 0, 0, 0, 0,
                    false, false, false,
                    persistedIncidents,
                    "Exception:PostGuardRest",
                    "Post-guard compensatory rest: " + exception.reason()
            );
        }

        boolean hasExplicitShiftOrGuard = exception != null
                && (exception.type() == ShiftExceptionType.GUARD_DUTY || exception.type() == ShiftExceptionType.SHIFT_OVERRIDE);

        boolean isHoliday = holiday != null;
        if (isHoliday && !hasExplicitShiftOrGuard && dayEvents.isEmpty()
                && (schedule == null || schedule.type() != ScheduleType.SHIFT_GUARD)) {
            return new DailyAttendanceSummary(
                    employee.id(), employee.code(), employee.fullName(), employee.workCenter(),
                    date,
                    schedule != null ? schedule.id() : null,
                    schedule != null ? schedule.name() : null,
                    schedule != null ? schedule.type() : null,
                    PresenceStatus.HOLIDAY,
                    List.of(), dayEvents, List.of(),
                    0, 0, 0, 0, 0,
                    false, false, false,
                    persistedIncidents,
                    "HolidayCalendarRule",
                    "Public holiday: " + holiday.name() + " (" + holiday.workCenter() + ")."
            );
        }

        if (schedule != null && !schedule.isWorkingDay(date.getDayOfWeek()) && !hasExplicitShiftOrGuard && dayEvents.isEmpty()) {
            return new DailyAttendanceSummary(
                    employee.id(), employee.code(), employee.fullName(), employee.workCenter(),
                    date, schedule.id(), schedule.name(), schedule.type(),
                    PresenceStatus.REST_DAY,
                    List.of(), dayEvents, List.of(),
                    0, 0, 0, 0, 0,
                    false, false, false,
                    persistedIncidents,
                    "NonWorkingDay",
                    "Rest day according to weekly schedule."
            );
        }

        ScheduleType effectiveType = hasExplicitShiftOrGuard && exception.type() == ShiftExceptionType.GUARD_DUTY
                ? ScheduleType.SHIFT_GUARD
                : schedule.type();

        List<TimeSlot> effectiveSlots = hasExplicitShiftOrGuard
                ? List.of(exception.customSlot())
                : schedule.slots();

        ScheduleEvaluationRule rule = ruleRegistry.ruleFor(effectiveType);
        ScheduleEvaluationContext context = new ScheduleEvaluationContext(
                employee,
                date,
                schedule,
                effectiveSlots,
                dayEvents,
                nextDayEvents != null ? nextDayEvents : List.of(),
                isHoliday,
                exception,
                evaluationNow
        );

        RuleEvaluationResult result = rule.evaluate(context);
        List<Incident> mergedIncidents = mergeIncidents(result.detectedIncidents(), persistedIncidents);

        PresenceStatus finalStatus = adjustStatusIfAllIncidentsJustified(result.status(), mergedIncidents, result.workedMinutes());

        long deviation = result.workedMinutes() - result.expectedMinutes();

        return new DailyAttendanceSummary(
                employee.id(),
                employee.code(),
                employee.fullName(),
                employee.workCenter(),
                date,
                schedule != null ? schedule.id() : null,
                schedule != null ? schedule.name() : null,
                effectiveType,
                finalStatus,
                result.effectiveSlots(),
                dayEvents,
                result.intervals(),
                result.expectedMinutes(),
                result.workedMinutes(),
                deviation,
                result.lateMinutes(),
                result.earlyDepartureMinutes(),
                result.holidayWorked(),
                result.guardDuty(),
                result.postGuardRestRecommended(),
                mergedIncidents,
                result.ruleName(),
                result.notes()
        );
    }

    public PeriodAttendanceReport summarizePeriod(
            Employee employee,
            LocalDate startDate,
            LocalDate endDate,
            List<DailyAttendanceSummary> dailySummaries
    ) {
        long totalExpected = 0;
        long totalWorked = 0;
        long totalLate = 0;
        int daysPresent = 0;
        int daysAbsent = 0;
        int daysWithIncidents = 0;
        int holidayDaysWorked = 0;
        int guardDays = 0;

        for (DailyAttendanceSummary day : dailySummaries) {
            totalExpected += day.expectedMinutes();
            totalWorked += day.workedMinutes();
            totalLate += day.lateMinutes();

            if (day.workedMinutes() > 0 || day.status() == PresenceStatus.PRESENT || day.status() == PresenceStatus.ON_GUARD) {
                daysPresent++;
            } else if (day.status() == PresenceStatus.ABSENT && day.expectedMinutes() > 0) {
                daysAbsent++;
            }

            boolean hasOpenIncident = day.incidents().stream().anyMatch(i -> i.status() == IncidentStatus.OPEN);
            if (hasOpenIncident) {
                daysWithIncidents++;
            }
            if (day.holidayWorked()) {
                holidayDaysWorked++;
            }
            if (day.guardDuty()) {
                guardDays++;
            }
        }

        return new PeriodAttendanceReport(
                employee.id(),
                employee.code(),
                employee.fullName(),
                employee.workCenter(),
                startDate,
                endDate,
                totalExpected,
                totalWorked,
                totalWorked - totalExpected,
                daysPresent,
                daysAbsent,
                daysWithIncidents,
                totalLate,
                holidayDaysWorked,
                guardDays,
                dailySummaries
        );
    }

    private List<ClockEvent> filterOutOvernightClosingEvent(
            List<ClockEvent> rawDayEvents,
            List<ClockEvent> previousDayEvents
    ) {
        if (rawDayEvents == null || rawDayEvents.isEmpty()) {
            return List.of();
        }
        List<ClockEvent> sorted = rawDayEvents.stream()
                .sorted(Comparator.comparing(ClockEvent::timestamp))
                .collect(Collectors.toCollection(ArrayList::new));

        if (previousDayEvents != null && !previousDayEvents.isEmpty() && sorted.get(0).type() == ClockEventType.OUT) {
            ClockEvent lastPrev = previousDayEvents.stream()
                    .max(Comparator.comparing(ClockEvent::timestamp))
                    .orElse(null);
            if (lastPrev != null && lastPrev.type() == ClockEventType.IN) {
                sorted.remove(0);
            }
        }
        return sorted;
    }

    private List<Incident> mergeIncidents(List<Incident> detected, List<Incident> persisted) {
        Map<String, Incident> byId = persisted.stream()
                .collect(Collectors.toMap(Incident::id, Function.identity(), (a, b) -> a));

        List<Incident> merged = new ArrayList<>();
        for (Incident inc : detected) {
            merged.add(byId.getOrDefault(inc.id(), inc));
        }
        for (Incident p : persisted) {
            if (merged.stream().noneMatch(m -> m.id().equals(p.id()))) {
                merged.add(p);
            }
        }
        return merged;
    }

    private PresenceStatus adjustStatusIfAllIncidentsJustified(
            PresenceStatus original,
            List<Incident> incidents,
            long workedMinutes
    ) {
        if (incidents.isEmpty()) {
            return original;
        }
        boolean allJustifiedOrResolved = incidents.stream()
                .allMatch(i -> i.status() == IncidentStatus.JUSTIFIED || i.status() == IncidentStatus.RESOLVED);
        if (allJustifiedOrResolved && (original == PresenceStatus.LATE
                || original == PresenceStatus.EARLY_DEPARTURE
                || original == PresenceStatus.INCIDENT)) {
            return workedMinutes > 0 ? PresenceStatus.COMPLETED : original;
        }
        return original;
    }
}
