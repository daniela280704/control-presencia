package software.ulpgc.presence.domain.exception;

public class DuplicateClockEventException extends DomainException {
    public DuplicateClockEventException(String message) {
        super(ErrorCode.DUPLICATE_CLOCK_EVENT, message);
    }
}
