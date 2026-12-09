package software.ulpgc.presence.infrastructure.adapter.in.http.dto;

public record AssignScheduleRequest(
        String employeeId,
        String scheduleId,
        String startDate,
        String endDate,
        String notes,
        String actor
) {
}
