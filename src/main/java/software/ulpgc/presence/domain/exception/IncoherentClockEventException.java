package software.ulpgc.presence.domain.exception;

public class IncoherentClockEventException extends DomainException {
    public IncoherentClockEventException(String message) {
        super(ErrorCode.INCOHERENT_CLOCK_EVENT, message);
    }
}
