package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.Incident;
import software.ulpgc.presence.domain.model.IncidentStatus;
import software.ulpgc.presence.domain.model.IncidentType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository {
    Incident save(Incident incident);

    Optional<Incident> findById(String id);

    List<Incident> findByEmployeeAndDate(String employeeId, LocalDate date);

    List<Incident> findFiltered(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            IncidentType type,
            IncidentStatus status
    );

    void deleteOpenByEmployeeDateAndType(String employeeId, LocalDate date, IncidentType type);
}
