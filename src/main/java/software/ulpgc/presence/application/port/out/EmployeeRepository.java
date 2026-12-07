package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.Employee;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository {
    Employee save(Employee employee);

    Optional<Employee> findById(String id);

    Optional<Employee> findByCode(String code);

    List<Employee> findAll();
}
