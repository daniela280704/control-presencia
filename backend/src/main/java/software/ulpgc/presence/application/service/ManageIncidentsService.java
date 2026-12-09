package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.ManageIncidentsUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.application.port.out.IncidentRepository;
import software.ulpgc.presence.domain.exception.ResourceNotFoundException;
import software.ulpgc.presence.domain.model.Incident;
import software.ulpgc.presence.domain.model.IncidentStatus;
import software.ulpgc.presence.domain.model.IncidentType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class ManageIncidentsService implements ManageIncidentsUseCase {

    private final IncidentRepository incidentRepository;
    private final AuditLogRepository auditLogRepository;

    public ManageIncidentsService(IncidentRepository incidentRepository, AuditLogRepository auditLogRepository) {
        this.incidentRepository = incidentRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public List<Incident> listIncidents(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate,
            IncidentType type,
            IncidentStatus status
    ) {
        return incidentRepository.findFiltered(employeeId, startDate, endDate, type, status);
    }

    @Override
    public Incident justifyIncident(String incidentId, String justification, String actor) {
        Incident existing = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe ninguna incidencia con identificador: " + incidentId));

        Incident updated = existing.justify(justification, actor, Instant.now());
        Incident saved = incidentRepository.save(updated);

        AuditRecorder.record(
                auditLogRepository,
                saved.justifiedBy(),
                "JUSTIFY_INCIDENT",
                "INCIDENT",
                saved.id(),
                "Incidencia " + saved.type() + " del " + saved.date() + " justificada: " + saved.justification()
        );
        return saved;
    }

    @Override
    public Incident resolveIncident(String incidentId, String note, String actor) {
        Incident existing = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe ninguna incidencia con identificador: " + incidentId));

        Incident updated = existing.resolve(note, actor, Instant.now());
        Incident saved = incidentRepository.save(updated);

        AuditRecorder.record(
                auditLogRepository,
                saved.justifiedBy(),
                "RESOLVE_INCIDENT",
                "INCIDENT",
                saved.id(),
                "Incidencia " + saved.type() + " marcada como resuelta."
        );
        return saved;
    }
}
