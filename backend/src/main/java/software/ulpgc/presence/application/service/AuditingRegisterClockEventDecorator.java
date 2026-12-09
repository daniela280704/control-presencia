package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;

/**
 * Patrón Decorator (IS2 - Patrones estructurales):
 * Envuelve el caso de uso RegisterClockEventUseCase para añadir trazabilidad en el
 * registro de auditoría manteniendo el Principio de Responsabilidad Única (SRP).
 */
public class AuditingRegisterClockEventDecorator implements RegisterClockEventUseCase {

    private final RegisterClockEventUseCase wrapped;
    private final AuditLogRepository auditLogRepository;

    public AuditingRegisterClockEventDecorator(
            RegisterClockEventUseCase wrapped,
            AuditLogRepository auditLogRepository
    ) {
        this.wrapped = wrapped;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public ClockEventRegistrationResult register(RegisterClockCommand command) {
        ClockEventRegistrationResult result = wrapped.register(command);
        ClockEvent saved = result.event();
        DailyAttendanceSummary summary = result.dailySummary();

        AuditRecorder.record(
                auditLogRepository,
                summary.employeeCode(),
                "CLOCK_" + saved.type().name(),
                "CLOCK_EVENT",
                saved.id(),
                "Fichaje " + saved.type() + " de " + summary.employeeName()
                        + " a las " + saved.timestamp() + " desde " + saved.origin()
        );
        return result;
    }
}
