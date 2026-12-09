package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ShiftException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ShiftExceptionRepository {
    ShiftException save(ShiftException exception);

    Optional<ShiftException> findByEmployeeAndDate(String employeeId, LocalDate date);

    List<ShiftException> findByEmployeeAndPeriod(String employeeId, LocalDate startDate, LocalDate endDate);

    List<ShiftException> findAll();

    boolean deleteById(String id);
}
