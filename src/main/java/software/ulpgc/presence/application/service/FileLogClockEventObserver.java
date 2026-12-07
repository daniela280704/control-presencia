package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.out.ClockEventObserver;
import software.ulpgc.presence.application.port.out.TrackingEventFileStore;
import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;
import software.ulpgc.presence.domain.model.Employee;

/**
 * Observador concreto que vuelca cada fichaje en el almacenamiento diario append-only.
 */
public class FileLogClockEventObserver implements ClockEventObserver {

    private final TrackingEventFileStore fileEventStore;

    public FileLogClockEventObserver(TrackingEventFileStore fileEventStore) {
        this.fileEventStore = fileEventStore;
    }

    @Override
    public void onClockEventRegistered(ClockEvent event, Employee employee, DailyAttendanceSummary summary) {
        fileEventStore.append(event, employee.code());
    }
}
