package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ClockEvent;

import java.time.LocalDate;
import java.util.List;

public interface ClockEventRepository {
    ClockEvent save(ClockEvent event);

    List<ClockEvent> findByEmployeeAndDate(String employeeId, LocalDate date);

    List<ClockEvent> findByEmployeeAndDateRange(String employeeId, LocalDate startDate, LocalDate endDate);

    List<ClockEvent> findAllRecent(int limit);
}
