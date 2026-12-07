package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ScheduleAssignment;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ScheduleAssignmentRepository {
    ScheduleAssignment save(ScheduleAssignment assignment);

    List<ScheduleAssignment> findByEmployeeId(String employeeId);

    Optional<ScheduleAssignment> findActiveForEmployeeOnDate(String employeeId, LocalDate date);

    List<ScheduleAssignment> findAll();
}
