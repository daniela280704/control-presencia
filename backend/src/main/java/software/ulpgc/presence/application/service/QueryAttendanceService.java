package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.QueryAttendanceUseCase;
import software.ulpgc.presence.application.port.out.*;
import software.ulpgc.presence.domain.exception.DateOutOfPeriodException;
import software.ulpgc.presence.domain.exception.EmployeeNotFoundException;
import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.domain.service.AttendanceCalculator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class QueryAttendanceService implements QueryAttendanceUseCase {

    private static final long MAX_PERIOD_DAYS = 366;

    private final EmployeeRepository employeeRepository;
    private final ScheduleRepository scheduleRepository;
    private final ScheduleAssignmentRepository assignmentRepository;
    private final ShiftExceptionRepository shiftExceptionRepository;
    private final HolidayRepository holidayRepository;
    private final ClockEventRepository clockEventRepository;
    private final IncidentRepository incidentRepository;
    private final AttendanceCalculator attendanceCalculator;

    public QueryAttendanceService(
            EmployeeRepository employeeRepository,
            ScheduleRepository scheduleRepository,
            ScheduleAssignmentRepository assignmentRepository,
            ShiftExceptionRepository shiftExceptionRepository,
            HolidayRepository holidayRepository,
            ClockEventRepository clockEventRepository,
            IncidentRepository incidentRepository,
            AttendanceCalculator attendanceCalculator
    ) {
        this.employeeRepository = employeeRepository;
        this.scheduleRepository = scheduleRepository;
        this.assignmentRepository = assignmentRepository;
        this.shiftExceptionRepository = shiftExceptionRepository;
        this.holidayRepository = holidayRepository;
        this.clockEventRepository = clockEventRepository;
        this.incidentRepository = incidentRepository;
        this.attendanceCalculator = attendanceCalculator;
    }

    @Override
    public DailyAttendanceSummary getDailySummary(String employeeId, LocalDate date, LocalDateTime evaluationNow) {
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("El identificador de empleado es obligatorio.");
        }
        if (date == null) {
            throw new InvalidDataException("La fecha de consulta es obligatoria.");
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        return evaluateAndSyncIncidents(employee, date, evaluationNow != null ? evaluationNow : LocalDateTime.now());
    }

    @Override
    public PeriodAttendanceReport getPeriodReport(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime evaluationNow
    ) {
        validatePeriod(startDate, endDate);
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        LocalDateTime effectiveNow = evaluationNow != null ? evaluationNow : LocalDateTime.now();
        List<DailyAttendanceSummary> summaries = new ArrayList<>();
        LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            summaries.add(evaluateAndSyncIncidents(employee, cursor, effectiveNow));
            cursor = cursor.plusDays(1);
        }
        return attendanceCalculator.summarizePeriod(employee, startDate, endDate, summaries);
    }

    @Override
    public List<DailyAttendanceSummary> getCurrentPresenceBoard(LocalDate date, LocalDateTime evaluationNow) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        LocalDateTime effectiveNow = evaluationNow != null ? evaluationNow : LocalDateTime.now();

        List<Employee> employees = employeeRepository.findAll();
        List<DailyAttendanceSummary> board = new ArrayList<>();
        for (Employee employee : employees) {
            if (employee.active()) {
                board.add(evaluateAndSyncIncidents(employee, targetDate, effectiveNow));
            }
        }
        return board;
    }

    @Override
    public List<ClockEvent> getClockEvents(String employeeId, LocalDate startDate, LocalDate endDate) {
        validatePeriod(startDate, endDate);
        if (employeeId == null || employeeId.isBlank()) {
            throw new InvalidDataException("El identificador de empleado es obligatorio.");
        }
        employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
        return clockEventRepository.findByEmployeeAndDateRange(employeeId, startDate, endDate);
    }

    @Override
    public List<ClockEvent> getRecentClockEvents(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return clockEventRepository.findAllRecent(safeLimit);
    }

    @Override
    public String exportPeriodReportCsv(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime evaluationNow
    ) {
        PeriodAttendanceReport report = getPeriodReport(employeeId, startDate, endDate, evaluationNow);
        StringBuilder csv = new StringBuilder();
        csv.append("employee_code,employee_name,work_center,date,schedule_name,schedule_type,status,")
                .append("expected_minutes,worked_minutes,deviation_minutes,late_minutes,early_departure_minutes,")
                .append("holiday_worked,guard_duty,incidents_count,rule_applied\n");

        for (DailyAttendanceSummary d : report.dailySummaries()) {
            csv.append(escapeCsv(d.employeeCode())).append(',')
                    .append(escapeCsv(d.employeeName())).append(',')
                    .append(escapeCsv(d.workCenter())).append(',')
                    .append(d.date()).append(',')
                    .append(escapeCsv(d.scheduleName() != null ? d.scheduleName() : "")).append(',')
                    .append(d.scheduleType() != null ? d.scheduleType().name() : "").append(',')
                    .append(d.status().name()).append(',')
                    .append(d.expectedMinutes()).append(',')
                    .append(d.workedMinutes()).append(',')
                    .append(d.deviationMinutes()).append(',')
                    .append(d.lateMinutes()).append(',')
                    .append(d.earlyDepartureMinutes()).append(',')
                    .append(d.holidayWorked()).append(',')
                    .append(d.guardDuty()).append(',')
                    .append(d.incidents().size()).append(',')
                    .append(escapeCsv(d.ruleApplied())).append('\n');
        }
        return csv.toString();
    }

    DailyAttendanceSummary evaluateAndSyncIncidents(Employee employee, LocalDate date, LocalDateTime evaluationNow) {
        Schedule schedule = assignmentRepository.findActiveForEmployeeOnDate(employee.id(), date)
                .flatMap(a -> scheduleRepository.findById(a.scheduleId()))
                .orElse(null);

        ShiftException exception = shiftExceptionRepository.findByEmployeeAndDate(employee.id(), date).orElse(null);
        Holiday holiday = holidayRepository.findForDateAndWorkCenter(date, employee.workCenter()).orElse(null);

        List<ClockEvent> dayEvents = clockEventRepository.findByEmployeeAndDate(employee.id(), date);
        List<ClockEvent> prevDayEvents = clockEventRepository.findByEmployeeAndDate(employee.id(), date.minusDays(1));
        List<ClockEvent> nextDayEvents = clockEventRepository.findByEmployeeAndDate(employee.id(), date.plusDays(1));
        List<Incident> persistedIncidents = incidentRepository.findByEmployeeAndDate(employee.id(), date);

        DailyAttendanceSummary summary = attendanceCalculator.evaluateDay(
                employee,
                date,
                schedule,
                exception,
                holiday,
                dayEvents,
                prevDayEvents,
                nextDayEvents,
                persistedIncidents,
                evaluationNow
        );

        syncIncidents(employee.id(), date, summary);
        return summary;
    }

    private void syncIncidents(String employeeId, LocalDate date, DailyAttendanceSummary summary) {
        boolean hasMissingOut = summary.incidents().stream().anyMatch(i -> i.type() == IncidentType.MISSING_CLOCK_OUT);
        if (!hasMissingOut) {
            incidentRepository.deleteOpenByEmployeeDateAndType(employeeId, date, IncidentType.MISSING_CLOCK_OUT);
        }
        boolean hasAbsence = summary.incidents().stream().anyMatch(i -> i.type() == IncidentType.ABSENCE);
        if (!hasAbsence) {
            incidentRepository.deleteOpenByEmployeeDateAndType(employeeId, date, IncidentType.ABSENCE);
        }

        for (Incident incident : summary.incidents()) {
            if (incidentRepository.findById(incident.id()).isEmpty()) {
                incidentRepository.save(incident);
            }
        }
    }

    private void validatePeriod(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidDataException("Las fechas de inicio y fin del periodo son obligatorias.");
        }
        if (endDate.isBefore(startDate)) {
            throw new DateOutOfPeriodException(
                    "Rango de fechas inválido: la fecha de fin (" + endDate + ") es anterior a la de inicio (" + startDate + ").");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_PERIOD_DAYS) {
            throw new DateOutOfPeriodException("El periodo máximo consultable es de " + MAX_PERIOD_DAYS + " días.");
        }
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
