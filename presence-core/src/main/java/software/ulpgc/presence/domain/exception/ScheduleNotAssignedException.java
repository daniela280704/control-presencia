package software.ulpgc.presence.domain.exception;

import java.time.LocalDate;

public class ScheduleNotAssignedException extends DomainException {
    public ScheduleNotAssignedException(String employeeId, LocalDate date) {
        super(ErrorCode.SCHEDULE_NOT_ASSIGNED,
                "Employee " + employeeId + " has no schedule assigned for date " + date);
    }
}
