package software.ulpgc.presence.domain.rule;

import software.ulpgc.presence.domain.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ScheduleEvaluationContext(
        Employee employee,
        LocalDate date,
        Schedule schedule,
        List<TimeSlot> effectiveSlots,
        List<ClockEvent> dayEvents,
        List<ClockEvent> nextDayEarlyOutEvents,
        boolean isHoliday,
        ShiftException shiftException,
        LocalDateTime evaluationNow
) {
}
