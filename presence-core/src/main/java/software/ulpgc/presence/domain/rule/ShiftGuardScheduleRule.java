package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Regla explícita para turnos rotatorios y guardias de cobertura continua (p. ej. Hospital).
 * Soporta turnos nocturnos que cruzan medianoche (22:00-08:00), guardias de 24h,
 * cobertura en festivos y recomendación automática de descanso post-guardia.
 */
public class ShiftGuardScheduleRule implements ScheduleEvaluationRule {

    public static final String RULE_NAME = "ShiftGuardScheduleRule";
    private static final long GUARD_REST_THRESHOLD_MINUTES = 960; // 16 horas

    @Override
    public ScheduleType supportedType() {
        return ScheduleType.SHIFT_GUARD;
    }

    @Override
    public RuleEvaluationResult evaluate(ScheduleEvaluationContext context) {
        boolean isGuardDuty = context.shiftException() != null
                && context.shiftException().type() == ShiftExceptionType.GUARD_DUTY;

        TimeSlot activeSlot = resolveActiveSlot(context);
        LocalDateTime slotStart = activeSlot.startOn(context.date());
        LocalDateTime slotEnd = activeSlot.endOn(context.date());
        long expectedMinutes = activeSlot.durationMinutes();
        int grace = context.schedule().graceMinutes();

        if (expectedMinutes >= GUARD_REST_THRESHOLD_MINUTES) {
            isGuardDuty = true;
        }

        List<ClockEvent> combinedEvents = buildRelevantEvents(context, activeSlot, slotEnd);
        List<WorkInterval> intervals = RuleEvaluationSupport.pairChronologicalEvents(combinedEvents);
        List<Incident> incidents = new ArrayList<>();

        if (intervals.isEmpty()) {
            if (RuleEvaluationSupport.isPastSlotStartPlusGrace(context.evaluationNow(), slotStart, grace)) {
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.ABSENCE,
                        activeSlot.label(),
                        "Ausencia en " + (isGuardDuty ? "guardia" : "turno") + " '" + activeSlot.label()
                                + "' (" + activeSlot.startTime() + "-" + activeSlot.endTime() + ").",
                        -expectedMinutes
                ));
                return new RuleEvaluationResult(
                        PresenceStatus.ABSENT,
                        List.of(activeSlot),
                        intervals,
                        expectedMinutes,
                        0,
                        0,
                        0,
                        false,
                        isGuardDuty,
                        false,
                        incidents,
                        RULE_NAME,
                        "Cobertura no iniciada en " + activeSlot.label() + "."
                );
            }
            return new RuleEvaluationResult(
                    PresenceStatus.ABSENT,
                    List.of(activeSlot),
                    intervals,
                    expectedMinutes,
                    0,
                    0,
                    0,
                    false,
                    isGuardDuty,
                    false,
                    incidents,
                    RULE_NAME,
                    "Turno/guardia pendiente de inicio."
            );
        }

        long workedMinutes = intervals.stream().mapToLong(WorkInterval::workedMinutes).sum();
        long lateMinutes = 0;
        long earlyDepartureMinutes = 0;

        LocalDateTime firstIn = intervals.get(0).clockIn();
        if (firstIn.isAfter(slotStart.plusMinutes(grace))) {
            lateMinutes = Duration.between(slotStart, firstIn).toMinutes();
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.LATE_ARRIVAL,
                    activeSlot.label(),
                    "Retraso de " + lateMinutes + " min al relevo de '" + activeSlot.label() + "'.",
                    -lateMinutes
            ));
        }

        WorkInterval lastInterval = intervals.get(intervals.size() - 1);
        if (lastInterval.isOpen()) {
            if (RuleEvaluationSupport.isPastMissingOutThreshold(context.evaluationNow(), slotEnd)) {
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.MISSING_CLOCK_OUT,
                        activeSlot.label(),
                        "Salida de relevo pendiente tras finalizar '" + activeSlot.label() + "'.",
                        0
                ));
                return new RuleEvaluationResult(
                        PresenceStatus.PENDING_CLOCK_OUT,
                        List.of(activeSlot),
                        intervals,
                        expectedMinutes,
                        workedMinutes,
                        lateMinutes,
                        0,
                        context.isHoliday(),
                        isGuardDuty,
                        false,
                        incidents,
                        RULE_NAME,
                        "Relevo de salida pendiente en " + activeSlot.label() + "."
                );
            }
            PresenceStatus activeStatus = isGuardDuty
                    ? PresenceStatus.ON_GUARD
                    : (lateMinutes > 0 ? PresenceStatus.LATE : PresenceStatus.PRESENT);
            return new RuleEvaluationResult(
                    activeStatus,
                    List.of(activeSlot),
                    intervals,
                    expectedMinutes,
                    workedMinutes,
                    lateMinutes,
                    0,
                    context.isHoliday(),
                    isGuardDuty,
                    false,
                    incidents,
                    RULE_NAME,
                    isGuardDuty
                            ? "Empleado actualmente en guardia activa (" + activeSlot.label() + ")."
                            : "Empleado en turno activo (" + activeSlot.label() + ")."
            );
        }

        LocalDateTime lastOut = lastInterval.clockOut();
        if (lastOut.isBefore(slotEnd.minusMinutes(RuleEvaluationSupport.EARLY_DEPARTURE_TOLERANCE_MINUTES))) {
            earlyDepartureMinutes = Duration.between(lastOut, slotEnd).toMinutes();
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.EARLY_DEPARTURE,
                    activeSlot.label(),
                    "Salida anticipada de " + earlyDepartureMinutes + " min antes del relevo en '" + activeSlot.label() + "'.",
                    -earlyDepartureMinutes
            ));
        }

        long overtime = workedMinutes - expectedMinutes;
        if (overtime > RuleEvaluationSupport.OVERTIME_THRESHOLD_MINUTES) {
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.OVERTIME,
                    activeSlot.label(),
                    "Prolongación de " + overtime + " min en '" + activeSlot.label() + "'.",
                    overtime
            ));
        }

        boolean postGuardRestRecommended = isGuardDuty && workedMinutes >= GUARD_REST_THRESHOLD_MINUTES;
        boolean holidayWorked = context.isHoliday() && workedMinutes > 0;

        PresenceStatus status;
        if (lateMinutes > 0 && earlyDepartureMinutes > 0) {
            status = PresenceStatus.INCIDENT;
        } else if (earlyDepartureMinutes > 0) {
            status = PresenceStatus.EARLY_DEPARTURE;
        } else if (lateMinutes > 0) {
            status = PresenceStatus.LATE;
        } else {
            status = PresenceStatus.COMPLETED;
        }

        StringBuilder note = new StringBuilder("Cobertura de '").append(activeSlot.label()).append("' evaluada.");
        if (postGuardRestRecommended) {
            note.append(" Se recomienda descanso compensatorio post-guardia (saliente).");
        }
        if (holidayWorked) {
            note.append(" Cobertura realizada en día festivo.");
        }

        return new RuleEvaluationResult(
                status,
                List.of(activeSlot),
                intervals,
                expectedMinutes,
                workedMinutes,
                lateMinutes,
                earlyDepartureMinutes,
                holidayWorked,
                isGuardDuty,
                postGuardRestRecommended,
                incidents,
                RULE_NAME,
                note.toString()
        );
    }

    private TimeSlot resolveActiveSlot(ScheduleEvaluationContext context) {
        if (context.shiftException() != null && context.shiftException().customSlot() != null) {
            return context.shiftException().customSlot();
        }
        List<TimeSlot> candidates = context.effectiveSlots();
        if (candidates.size() == 1 || context.dayEvents().isEmpty()) {
            return candidates.get(0);
        }

        ClockEvent firstIn = context.dayEvents().stream()
                .filter(e -> e.type() == ClockEventType.IN)
                .min(Comparator.comparing(ClockEvent::timestamp))
                .orElse(null);

        if (firstIn == null) {
            return candidates.get(0);
        }

        TimeSlot best = candidates.get(0);
        long minDiff = Long.MAX_VALUE;
        for (TimeSlot slot : candidates) {
            long diff = Math.abs(Duration.between(slot.startOn(context.date()), firstIn.timestamp()).toMinutes());
            if (diff < minDiff) {
                minDiff = diff;
                best = slot;
            }
        }
        return best;
    }

    private List<ClockEvent> buildRelevantEvents(
            ScheduleEvaluationContext context,
            TimeSlot activeSlot,
            LocalDateTime slotEnd
    ) {
        List<ClockEvent> events = new ArrayList<>(context.dayEvents());
        events.sort(Comparator.comparing(ClockEvent::timestamp));

        if (activeSlot.crossesMidnight() && !events.isEmpty()) {
            ClockEvent last = events.get(events.size() - 1);
            if (last.type() == ClockEventType.IN && context.nextDayEarlyOutEvents() != null) {
                context.nextDayEarlyOutEvents().stream()
                        .filter(e -> e.type() == ClockEventType.OUT)
                        .filter(e -> !e.timestamp().isAfter(slotEnd.plusHours(4)))
                        .min(Comparator.comparing(ClockEvent::timestamp))
                        .ifPresent(events::add);
            }
        }
        return events;
    }
}
