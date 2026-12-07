package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;
import software.ulpgc.presence.domain.model.Employee;

/**
 * Patrón Observer (IS2 - Patrones de comportamiento):
 * Contrato para suscriptores que reaccionan al registro de un fichaje sin acoplar
 * el caso de uso principal a mecanismos concretos de trazabilidad o notificación.
 */
@FunctionalInterface
public interface ClockEventObserver {
    void onClockEventRegistered(ClockEvent event, Employee employee, DailyAttendanceSummary summary);
}
