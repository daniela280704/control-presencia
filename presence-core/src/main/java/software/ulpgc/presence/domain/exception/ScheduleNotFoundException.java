package software.ulpgc.presence.domain.exception;

public class ScheduleNotFoundException extends DomainException {
    public ScheduleNotFoundException(String scheduleId) {
        super(ErrorCode.SCHEDULE_NOT_FOUND, "No schedule found with ID: " + scheduleId);
    }
}
