package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Regla explícita para horarios corridos de oficina (p. ej. 08:00 - 15:00).
 * Evalúa un único tramo continuo diario respetando el margen de cortesía.
 */
public class ContinuousScheduleRule implements ScheduleEvaluationRule {

    public static final String RULE_NAME = "ContinuousScheduleRule";

    @Override
    public ScheduleType supportedType() {
        return ScheduleType.CONTINUOUS;
    }

    @Override
    public RuleEvaluationResult evaluate(ScheduleEvaluationContext context) {
        TimeSlot slot = context.effectiveSlots().get(0);
        LocalDateTime slotStart = slot.startOn(context.date());
        LocalDateTime slotEnd = slot.endOn(context.date());
        long expectedMinutes = slot.durationMinutes();
        int grace = context.schedule().graceMinutes();

        List<WorkInterval> intervals = RuleEvaluationSupport.pairChronologicalEvents(context.dayEvents());
        List<Incident> incidents = new ArrayList<>();

        if (intervals.isEmpty()) {
            if (RuleEvaluationSupport.isPastSlotStartPlusGrace(context.evaluationNow(), slotStart, grace)) {
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.ABSENCE,
                        slot.label(),
                        "Ausencia sin fichajes en jornada continua (" + slot.startTime() + "-" + slot.endTime() + ").",
                        -expectedMinutes
                ));
                return new RuleEvaluationResult(
                        PresenceStatus.ABSENT,
                        List.of(slot),
                        intervals,
                        expectedMinutes,
                        0,
                        0,
                        0,
                        false,
                        false,
                        false,
                        incidents,
                        RULE_NAME,
                        "Sin fichajes registrados para la jornada continua."
                );
            }
            return new RuleEvaluationResult(
                    PresenceStatus.ABSENT,
                    List.of(slot),
                    intervals,
                    expectedMinutes,
                    0,
                    0,
                    0,
                    false,
                    false,
                    false,
                    incidents,
                    RULE_NAME,
                    "Jornada pendiente de inicio."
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
                    slot.label(),
                    "Entrada tardía de " + lateMinutes + " min en jornada continua (hora entrada " + firstIn.toLocalTime() + ").",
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
                        slot.label(),
                        "Salida pendiente sin registrar tras finalizar la jornada (" + slot.endTime() + ").",
                        0
                ));
                return new RuleEvaluationResult(
                        PresenceStatus.PENDING_CLOCK_OUT,
                        List.of(slot),
                        intervals,
                        expectedMinutes,
                        workedMinutes,
                        lateMinutes,
                        0,
                        context.isHoliday() && workedMinutes > 0,
                        false,
                        false,
                        incidents,
                        RULE_NAME,
                        "Fichaje de entrada abierto sin salida registrada."
                );
            }
            PresenceStatus activeStatus = lateMinutes > 0 ? PresenceStatus.LATE : PresenceStatus.PRESENT;
            return new RuleEvaluationResult(
                    activeStatus,
                    List.of(slot),
                    intervals,
                    expectedMinutes,
                    workedMinutes,
                    lateMinutes,
                    0,
                    context.isHoliday(),
                    false,
                    false,
                    incidents,
                    RULE_NAME,
                    "Empleado actualmente presente en jornada continua."
            );
        }

        LocalDateTime lastOut = lastInterval.clockOut();
        if (lastOut.isBefore(slotEnd.minusMinutes(RuleEvaluationSupport.EARLY_DEPARTURE_TOLERANCE_MINUTES))) {
            earlyDepartureMinutes = Duration.between(lastOut, slotEnd).toMinutes();
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.EARLY_DEPARTURE,
                    slot.label(),
                    "Salida anticipada de " + earlyDepartureMinutes + " min (hora salida " + lastOut.toLocalTime() + ").",
                    -earlyDepartureMinutes
            ));
        }

        long overtime = workedMinutes - expectedMinutes;
        if (overtime > RuleEvaluationSupport.OVERTIME_THRESHOLD_MINUTES) {
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.OVERTIME,
                    slot.label(),
                    "Exceso horario de " + overtime + " min sobre la jornada continua esperada.",
                    overtime
            ));
        }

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

        return new RuleEvaluationResult(
                status,
                List.of(slot),
                intervals,
                expectedMinutes,
                workedMinutes,
                lateMinutes,
                earlyDepartureMinutes,
                context.isHoliday() && workedMinutes > 0,
                false,
                false,
                incidents,
                RULE_NAME,
                "Evaluación de jornada continua completada."
        );
    }
}
