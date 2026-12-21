package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Explicit evaluation rule for continuous office schedules (e.g., 08:00 - 15:00).
 * Evaluates a single continuous daily time slot while respecting the grace period.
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
                        "Absence with no clock events on continuous shift (" + slot.startTime() + "-" + slot.endTime() + ").",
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
                        "No clock events recorded for continuous shift."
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
                    "Shift pending start."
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
                    "Late arrival of " + lateMinutes + " min on continuous shift (clock-in " + firstIn.toLocalTime() + ").",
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
                        "Pending clock-out not recorded after shift end (" + slot.endTime() + ").",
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
                        "Open clock-in with no recorded clock-out."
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
                    "Employee currently present on continuous shift."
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
                    "Early departure of " + earlyDepartureMinutes + " min (clock-out " + lastOut.toLocalTime() + ").",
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
                    "Overtime of " + overtime + " min beyond expected continuous shift.",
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
                "Continuous shift evaluation completed."
        );
    }
}
