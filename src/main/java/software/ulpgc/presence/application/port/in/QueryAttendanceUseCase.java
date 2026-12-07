package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;
import software.ulpgc.presence.domain.model.PeriodAttendanceReport;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface QueryAttendanceUseCase {

    DailyAttendanceSummary getDailySummary(String employeeId, LocalDate date, LocalDateTime evaluationNow);

    PeriodAttendanceReport getPeriodReport(String employeeId, LocalDate startDate, LocalDate endDate, LocalDateTime evaluationNow);

    List<DailyAttendanceSummary> getCurrentPresenceBoard(LocalDate date, LocalDateTime evaluationNow);

    List<ClockEvent> getClockEvents(String employeeId, LocalDate startDate, LocalDate endDate);

    List<ClockEvent> getRecentClockEvents(int limit);

    String exportPeriodReportCsv(String employeeId, LocalDate startDate, LocalDate endDate, LocalDateTime evaluationNow);
}
