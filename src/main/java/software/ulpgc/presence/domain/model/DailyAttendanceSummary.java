package software.ulpgc.presence.domain.model;

import java.time.LocalDate;
import java.util.List;

public record DailyAttendanceSummary(
        String employeeId,
        String employeeCode,
        String employeeName,
        String workCenter,
        LocalDate date,
        String scheduleId,
        String scheduleName,
        ScheduleType scheduleType,
        PresenceStatus status,
        List<TimeSlot> expectedSlots,
        List<ClockEvent> clockEvents,
        List<WorkInterval> intervals,
        long expectedMinutes,
        long workedMinutes,
        long deviationMinutes,
        long lateMinutes,
        long earlyDepartureMinutes,
        boolean holidayWorked,
        boolean guardDuty,
        boolean postGuardRestRecommended,
        List<Incident> incidents,
        String ruleApplied,
        String notes
) {
}
