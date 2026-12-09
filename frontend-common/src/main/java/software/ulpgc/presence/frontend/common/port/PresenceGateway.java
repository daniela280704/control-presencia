package software.ulpgc.presence.frontend.common.port;

import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Puerto de comunicación sustituible entre las aplicaciones frontend y el backend.
 * Ningún frontend accede directamente a la base de datos ni a clases del backend.
 */
public interface PresenceGateway {

    String baseUrl();

    HealthStatus checkHealth();

    List<Employee> listEmployees();

    Employee createEmployee(CreateEmployeePayload payload);

    ClockRegistrationResponse registerClockEvent(RegisterClockPayload payload);

    List<ClockEvent> listClockEvents(String employeeId, LocalDate from, LocalDate to, Integer limit);

    List<DailyAttendanceSummary> getCurrentPresenceBoard(LocalDate date);

    DailyAttendanceSummary getDailySummary(String employeeId, LocalDate date);

    PeriodAttendanceReport getPeriodReport(String employeeId, LocalDate from, LocalDate to);

    String exportReport(String employeeId, LocalDate from, LocalDate to, String format);

    List<Schedule> listSchedules();

    Schedule getSchedule(String id);

    Schedule createSchedule(SaveSchedulePayload payload);

    Schedule updateSchedule(String id, SaveSchedulePayload payload);

    void deleteSchedule(String id, String actor);

    List<ScheduleAssignment> listAssignments(String employeeId);

    ScheduleAssignment assignSchedule(AssignSchedulePayload payload);

    List<ShiftException> listShiftExceptions(String employeeId);

    ShiftException registerShiftException(ShiftExceptionPayload payload);

    void deleteShiftException(String id, String actor);

    List<Incident> listIncidents(String employeeId, LocalDate from, LocalDate to, IncidentType type, IncidentStatus status);

    Incident justifyIncident(String id, String justification, String actor);

    Incident resolveIncident(String id, String note, String actor);

    List<Holiday> listHolidays();

    Holiday createHoliday(CreateHolidayPayload payload);

    void deleteHoliday(String id, String actor);

    List<AuditEntry> listAuditLogs(int limit);
}
