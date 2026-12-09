package software.ulpgc.presence.frontend.common.port;

import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;

import java.util.List;

public final class GatewayPayloads {

    private GatewayPayloads() {
    }

    public record HealthStatus(
            String status,
            String service,
            String version,
            String timestamp
    ) {
    }

    public record ClockRegistrationResponse(
            ClockEvent event,
            DailyAttendanceSummary dailySummary
    ) {
    }

    public record RegisterClockPayload(
            String employeeId,
            String type,
            String timestamp,
            String origin,
            String notes
    ) {
    }

    public record CreateEmployeePayload(
            String code,
            String fullName,
            String department,
            String workCenter,
            String role,
            String actor
    ) {
    }

    public record TimeSlotPayload(
            String label,
            String startTime,
            String endTime,
            boolean crossesMidnight
    ) {
    }

    public record SaveSchedulePayload(
            String code,
            String name,
            String description,
            String type,
            String workCenter,
            List<String> workingDays,
            List<TimeSlotPayload> slots,
            Integer graceMinutes,
            String actor
    ) {
    }

    public record AssignSchedulePayload(
            String employeeId,
            String scheduleId,
            String startDate,
            String endDate,
            String notes,
            String actor
    ) {
    }

    public record ShiftExceptionPayload(
            String employeeId,
            String date,
            String type,
            TimeSlotPayload customSlot,
            String reason,
            String actor
    ) {
    }

    public record CreateHolidayPayload(
            String date,
            String name,
            String workCenter,
            String actor
    ) {
    }
}
