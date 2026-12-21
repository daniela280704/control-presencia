package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;
import software.ulpgc.presence.domain.model.Employee;

/**
 * Observer Pattern (Behavioral Design Patterns):
 * Contract for subscribers reacting to clock event registrations without coupling
 * the primary use case to concrete traceability or notification mechanisms.
 */
@FunctionalInterface
public interface ClockEventObserver {
    void onClockEventRegistered(ClockEvent event, Employee employee, DailyAttendanceSummary summary);
}
