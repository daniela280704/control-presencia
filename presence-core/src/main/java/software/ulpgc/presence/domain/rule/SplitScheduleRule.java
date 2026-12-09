package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Regla explícita para horarios partidos de tienda o restaurante (p. ej. 11:00-15:30 y 19:00-23:30).
 * Evalúa cada tramo de forma independiente y no contabiliza la pausa intermedia como tiempo trabajado.
 */
public class SplitScheduleRule implements ScheduleEvaluationRule {

    public static final String RULE_NAME = "SplitScheduleRule";

    @Override
    public ScheduleType supportedType() {
        return ScheduleType.SPLIT;
    }

    @Override
    public RuleEvaluationResult evaluate(ScheduleEvaluationContext context) {
        List<TimeSlot> sortedSlots = context.effectiveSlots().stream()
                .sorted(Comparator.comparing(TimeSlot::startTime))
                .toList();
        long expectedMinutes = sortedSlots.stream().mapToLong(TimeSlot::durationMinutes).sum();
        int grace = context.schedule().graceMinutes();

        List<WorkInterval> intervals = RuleEvaluationSupport.pairChronologicalEvents(context.dayEvents());
        List<Incident> incidents = new ArrayList<>();

        if (intervals.isEmpty()) {
            TimeSlot firstSlot = sortedSlots.get(0);
            if (RuleEvaluationSupport.isPastSlotStartPlusGrace(context.evaluationNow(), firstSlot.startOn(context.date()), grace)) {
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.ABSENCE,
                        "ALL_SLOTS",
                        "Ausencia completa en horario partido (" + sortedSlots.size() + " tramos sin fichajes).",
                        -expectedMinutes
                ));
                return new RuleEvaluationResult(
                        PresenceStatus.ABSENT,
                        sortedSlots,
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
                        "Sin fichajes en ninguno de los tramos del horario partido."
                );
            }
            return new RuleEvaluationResult(
                    PresenceStatus.ABSENT,
                    sortedSlots,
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
                    "Horario partido pendiente de inicio."
            );
        }

        long workedMinutes = intervals.stream().mapToLong(WorkInterval::workedMinutes).sum();
        long totalLateMinutes = 0;
        long totalEarlyDepartureMinutes = 0;
        boolean hasOpenActiveInterval = false;
        boolean hasMissingClockOut = false;
        int missedSlots = 0;

        List<WorkInterval> remainingIntervals = new ArrayList<>(intervals);

        for (TimeSlot slot : sortedSlots) {
            LocalDateTime slotStart = slot.startOn(context.date());
            LocalDateTime slotEnd = slot.endOn(context.date());

            WorkInterval matched = findBestMatchingInterval(slotStart, slotEnd, remainingIntervals);
            if (matched == null) {
                if (RuleEvaluationSupport.isPastSlotStartPlusGrace(context.evaluationNow(), slotStart, grace)) {
                    missedSlots++;
                    incidents.add(RuleEvaluationSupport.deterministicIncident(
                            context.employee().id(),
                            context.date(),
                            IncidentType.ABSENCE,
                            slot.label(),
                            "Ausencia en tramo '" + slot.label() + "' (" + slot.startTime() + "-" + slot.endTime() + ").",
                            -slot.durationMinutes()
                    ));
                }
                continue;
            }

            remainingIntervals.remove(matched);

            if (matched.clockIn().isAfter(slotStart.plusMinutes(grace))) {
                long late = Duration.between(slotStart, matched.clockIn()).toMinutes();
                totalLateMinutes += late;
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.LATE_ARRIVAL,
                        slot.label(),
                        "Retraso de " + late + " min en tramo '" + slot.label() + "' (entrada " + matched.clockIn().toLocalTime() + ").",
                        -late
                ));
            }

            if (matched.isOpen()) {
                if (RuleEvaluationSupport.isPastMissingOutThreshold(context.evaluationNow(), slotEnd)) {
                    hasMissingClockOut = true;
                    incidents.add(RuleEvaluationSupport.deterministicIncident(
                            context.employee().id(),
                            context.date(),
                            IncidentType.MISSING_CLOCK_OUT,
                            slot.label(),
                            "Salida pendiente en tramo '" + slot.label() + "' (fin esperado " + slot.endTime() + ").",
                            0
                    ));
                } else {
                    hasOpenActiveInterval = true;
                }
            } else if (matched.clockOut().isBefore(slotEnd.minusMinutes(RuleEvaluationSupport.EARLY_DEPARTURE_TOLERANCE_MINUTES))) {
                long early = Duration.between(matched.clockOut(), slotEnd).toMinutes();
                totalEarlyDepartureMinutes += early;
                incidents.add(RuleEvaluationSupport.deterministicIncident(
                        context.employee().id(),
                        context.date(),
                        IncidentType.EARLY_DEPARTURE,
                        slot.label(),
                        "Salida anticipada de " + early + " min en tramo '" + slot.label() + "' (salida " + matched.clockOut().toLocalTime() + ").",
                        -early
                ));
            }
        }

        long overtime = workedMinutes - expectedMinutes;
        if (overtime > RuleEvaluationSupport.OVERTIME_THRESHOLD_MINUTES) {
            incidents.add(RuleEvaluationSupport.deterministicIncident(
                    context.employee().id(),
                    context.date(),
                    IncidentType.OVERTIME,
                    "SPLIT_TOTAL",
                    "Exceso horario de " + overtime + " min en el cómputo total del horario partido.",
                    overtime
            ));
        }

        PresenceStatus status;
        if (hasMissingClockOut) {
            status = PresenceStatus.PENDING_CLOCK_OUT;
        } else if (hasOpenActiveInterval) {
            status = totalLateMinutes > 0 ? PresenceStatus.LATE : PresenceStatus.PRESENT;
        } else if (missedSlots > 0) {
            status = PresenceStatus.INCIDENT;
        } else if (totalLateMinutes > 0 && totalEarlyDepartureMinutes > 0) {
            status = PresenceStatus.INCIDENT;
        } else if (totalEarlyDepartureMinutes > 0) {
            status = PresenceStatus.EARLY_DEPARTURE;
        } else if (totalLateMinutes > 0) {
            status = PresenceStatus.LATE;
        } else {
            status = PresenceStatus.COMPLETED;
        }

        return new RuleEvaluationResult(
                status,
                sortedSlots,
                intervals,
                expectedMinutes,
                workedMinutes,
                totalLateMinutes,
                totalEarlyDepartureMinutes,
                context.isHoliday() && workedMinutes > 0,
                false,
                false,
                incidents,
                RULE_NAME,
                "Evaluación independiente de " + sortedSlots.size() + " tramos en horario partido."
        );
    }

    private WorkInterval findBestMatchingInterval(
            LocalDateTime slotStart,
            LocalDateTime slotEnd,
            List<WorkInterval> candidates
    ) {
        WorkInterval best = null;
        long bestDistance = Long.MAX_VALUE;
        for (WorkInterval candidate : candidates) {
            boolean overlapsOrNear = !candidate.clockIn().isAfter(slotEnd)
                    && (candidate.clockOut() == null || !candidate.clockOut().isBefore(slotStart.minusHours(2)));
            long distance = Math.abs(Duration.between(slotStart, candidate.clockIn()).toMinutes());
            if (overlapsOrNear && distance < bestDistance && distance <= 210) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }
}
