package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.ScheduleType;

public interface ScheduleEvaluationRule {
    ScheduleType supportedType();

    RuleEvaluationResult evaluate(ScheduleEvaluationContext context);
}
