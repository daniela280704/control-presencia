package software.ulpgc.presence.domain.exception;

public class InvalidDataException extends DomainException {
    public InvalidDataException(String message) {
        super(ErrorCode.INVALID_DATA, message);
    }
}
