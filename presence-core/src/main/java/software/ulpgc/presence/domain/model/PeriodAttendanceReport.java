package software.ulpgc.presence.domain.model;

import java.time.LocalDate;
import java.util.List;

public record PeriodAttendanceReport(
        String employeeId,
        String employeeCode,
        String employeeName,
        String workCenter,
        LocalDate startDate,
        LocalDate endDate,
        long totalExpectedMinutes,
        long totalWorkedMinutes,
        long totalDeviationMinutes,
        int daysPresent,
        int daysAbsent,
        int daysWithIncidents,
        long totalLateMinutes,
        int holidayDaysWorked,
        int guardDays,
        List<DailyAttendanceSummary> dailySummaries
) {
}
