package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ClockEvent;

/**
 * Outbound port for auditable append-only persistence of clock events
 * in daily log files (inspired by the EventStore / FileEventStore pattern).
 */
public interface TrackingEventFileStore {
    void append(ClockEvent event, String employeeCode);
}
