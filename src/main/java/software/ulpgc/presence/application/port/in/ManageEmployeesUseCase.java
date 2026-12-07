package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.Employee;

import java.util.List;

public interface ManageEmployeesUseCase {

    Employee createEmployee(CreateEmployeeCommand command);

    List<Employee> listEmployees();

    Employee getEmployee(String employeeId);

    record CreateEmployeeCommand(
            String code,
            String fullName,
            String department,
            String workCenter,
            String role,
            String actor
    ) {
    }
}
