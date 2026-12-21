package software.ulpgc.presence.domain.exception;

public class EmployeeNotFoundException extends DomainException {
    public EmployeeNotFoundException(String employeeId) {
        super(ErrorCode.EMPLOYEE_NOT_FOUND, "No employee found with ID: " + employeeId);
    }
}
