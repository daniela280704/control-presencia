package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface ManageSchedulesUseCase {

    Schedule createSchedule(SaveScheduleCommand command);

    Schedule updateSchedule(String scheduleId, SaveScheduleCommand command);

    void deleteSchedule(String scheduleId, String actor);

    List<Schedule> listSchedules();

    Schedule getSchedule(String scheduleId);

    ScheduleAssignment assignSchedule(AssignScheduleCommand command);

    List<ScheduleAssignment> listAssignments(String employeeId);

    ShiftException registerShiftException(RegisterShiftExceptionCommand command);

    List<ShiftException> listShiftExceptions(String employeeId);

    void deleteShiftException(String exceptionId, String actor);

    record SaveScheduleCommand(
            String code,
            String name,
            String description,
            ScheduleType type,
            String workCenter,
            Set<DayOfWeek> workingDays,
            List<TimeSlot> slots,
            int graceMinutes,
            String actor
    ) {
    }

    record AssignScheduleCommand(
            String employeeId,
            String scheduleId,
            LocalDate startDate,
            LocalDate endDate,
            String notes,
            String actor
    ) {
    }

    record RegisterShiftExceptionCommand(
            String employeeId,
            LocalDate date,
            ShiftExceptionType type,
            TimeSlot customSlot,
            String reason,
            String actor
    ) {
    }
}
