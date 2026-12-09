package software.ulpgc.presence.frontend.common.port;

public class ApiContractException extends RuntimeException {

    private final int status;
    private final String errorCode;
    private final String path;
    private final String timestamp;

    public ApiContractException(int status, String errorCode, String message, String path, String timestamp) {
        super(message != null && !message.isBlank() ? message : "Error de comunicación con el backend");
        this.status = status;
        this.errorCode = errorCode != null ? errorCode : "HTTP_ERROR";
        this.path = path != null ? path : "";
        this.timestamp = timestamp != null ? timestamp : "";
    }

    public int status() {
        return status;
    }

    public String errorCode() {
        return errorCode;
    }

    public String path() {
        return path;
    }

    public String timestamp() {
        return timestamp;
    }
}
