package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.Incident;
import software.ulpgc.presence.domain.model.IncidentStatus;
import software.ulpgc.presence.domain.model.IncidentType;

import java.time.LocalDate;
import java.util.List;

public interface ManageIncidentsUseCase {

    List<Incident> listIncidents(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            IncidentType type,
            IncidentStatus status
    );

    Incident justifyIncident(String incidentId, String justification, String actor);

    Incident resolveIncident(String incidentId, String note, String actor);
}
