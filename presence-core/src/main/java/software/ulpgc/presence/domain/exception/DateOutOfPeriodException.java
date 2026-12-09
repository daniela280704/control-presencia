package software.ulpgc.presence.domain.exception;

public class DateOutOfPeriodException extends DomainException {
    public DateOutOfPeriodException(String message) {
        super(ErrorCode.DATE_OUT_OF_PERIOD, message);
    }
}
