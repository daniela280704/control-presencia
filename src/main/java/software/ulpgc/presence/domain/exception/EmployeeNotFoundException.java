package software.ulpgc.presence.domain.exception;

public class EmployeeNotFoundException extends DomainException {
    public EmployeeNotFoundException(String employeeId) {
        super(ErrorCode.EMPLOYEE_NOT_FOUND, "No existe ningún empleado con identificador: " + employeeId);
    }
}
