package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.ScheduleType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ScheduleRuleRegistry {

    private final Map<ScheduleType, ScheduleEvaluationRule> rules = new EnumMap<>(ScheduleType.class);

    public ScheduleRuleRegistry(List<ScheduleEvaluationRule> ruleList) {
        for (ScheduleEvaluationRule rule : ruleList) {
            rules.put(rule.supportedType(), rule);
        }
    }

    public static ScheduleRuleRegistry withDefaultRules() {
        return new ScheduleRuleRegistry(List.of(
                new ContinuousScheduleRule(),
                new SplitScheduleRule(),
                new ShiftGuardScheduleRule()
        ));
    }

    public ScheduleEvaluationRule ruleFor(ScheduleType type) {
        ScheduleEvaluationRule rule = rules.get(type);
        if (rule == null) {
            throw new InvalidDataException("No existe una regla de cálculo registrada para el tipo de horario: " + type);
        }
        return rule;
    }
}
