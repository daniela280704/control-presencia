package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.Incident;
import software.ulpgc.presence.domain.model.PresenceStatus;
import software.ulpgc.presence.domain.model.TimeSlot;
import software.ulpgc.presence.domain.model.WorkInterval;

import java.util.List;

public record RuleEvaluationResult(
        PresenceStatus status,
        List<TimeSlot> effectiveSlots,
        List<WorkInterval> intervals,
        long expectedMinutes,
        long workedMinutes,
        long lateMinutes,
        long earlyDepartureMinutes,
        boolean holidayWorked,
        boolean guardDuty,
        boolean postGuardRestRecommended,
        List<Incident> detectedIncidents,
        String ruleName,
        String notes
) {
}
