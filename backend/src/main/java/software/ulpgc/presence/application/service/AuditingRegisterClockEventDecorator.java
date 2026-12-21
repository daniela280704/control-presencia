package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;

/**
 * Decorator Pattern (Structural Design Patterns):
 * Wraps the RegisterClockEventUseCase to add audit log traceability
 * while preserving the Single Responsibility Principle (SRP).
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
                "Clock " + saved.type() + " for " + summary.employeeName()
                        + " at " + saved.timestamp() + " via " + saved.origin()
        );
        return result;
    }
}
