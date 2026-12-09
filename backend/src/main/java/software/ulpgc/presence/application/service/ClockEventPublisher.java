package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.out.ClockEventObserver;
import software.ulpgc.presence.domain.model.ClockEvent;
import software.ulpgc.presence.domain.model.DailyAttendanceSummary;
import software.ulpgc.presence.domain.model.Employee;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Sujeto observable que mantiene los observadores de fichajes y difunde eventos
 * aplicando inversión de dependencias (DIP).
 */
public class ClockEventPublisher {

    private final List<ClockEventObserver> observers = new CopyOnWriteArrayList<>();

    public void subscribe(ClockEventObserver observer) {
        if (observer != null) {
            observers.add(observer);
        }
    }

    public void publish(ClockEvent event, Employee employee, DailyAttendanceSummary summary) {
        for (ClockEventObserver observer : observers) {
            observer.onClockEventRegistered(event, employee, summary);
        }
    }
}
