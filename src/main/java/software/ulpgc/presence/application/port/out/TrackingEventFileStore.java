package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.ClockEvent;

/**
 * Puerto de salida para persistencia auditable append-only de eventos de fichaje
 * en ficheros diarios (inspirado en el patrón EventStore / FileEventStore).
 */
public interface TrackingEventFileStore {
    void append(ClockEvent event, String employeeCode);
}
