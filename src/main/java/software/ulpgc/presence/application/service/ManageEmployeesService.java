package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.ManageEmployeesUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.application.port.out.EmployeeRepository;
import software.ulpgc.presence.domain.exception.EmployeeNotFoundException;
import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.Employee;

import java.util.List;
import java.util.UUID;

public class ManageEmployeesService implements ManageEmployeesUseCase {

    private final EmployeeRepository employeeRepository;
    private final AuditLogRepository auditLogRepository;

    public ManageEmployeesService(EmployeeRepository employeeRepository, AuditLogRepository auditLogRepository) {
        this.employeeRepository = employeeRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public Employee createEmployee(CreateEmployeeCommand command) {
        if (command == null) {
            throw new InvalidDataException("Los datos del empleado son obligatorios.");
        }
        String code = (command.code() == null || command.code().isBlank())
                ? "EMP-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()
                : command.code().trim().toUpperCase();

        if (employeeRepository.findByCode(code).isPresent()) {
            throw new InvalidDataException("Ya existe un empleado con el código " + code);
        }

        Employee employee = new Employee(
                "emp-" + UUID.randomUUID().toString().substring(0, 8),
                code,
                command.fullName().trim(),
                command.department(),
                command.workCenter(),
                command.role(),
                true
        );
        Employee saved = employeeRepository.save(employee);
        AuditRecorder.record(
                auditLogRepository,
                command.actor(),
                "CREATE_EMPLOYEE",
                "EMPLOYEE",
                saved.id(),
                "Alta de empleado " + saved.code() + " - " + saved.fullName() + " (" + saved.workCenter() + ")"
        );
        return saved;
    }

    @Override
    public List<Employee> listEmployees() {
        return employeeRepository.findAll();
    }

    @Override
    public Employee getEmployee(String employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));
    }
}
