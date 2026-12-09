package software.ulpgc.presence.application;

import org.junit.jupiter.api.Test;
import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.application.service.AuditingRegisterClockEventDecorator;
import software.ulpgc.presence.application.service.ClockEventPublisher;
import software.ulpgc.presence.domain.model.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DesignPatternsUnitTest {

    @Test
    void observerPattern_notifiesAllSubscribedObserversWithoutCoupling() {
        ClockEventPublisher publisher = new ClockEventPublisher();
        AtomicInteger notifications = new AtomicInteger(0);
        List<String> receivedCodes = new ArrayList<>();

        publisher.subscribe((event, employee, summary) -> {
            notifications.incrementAndGet();
            receivedCodes.add(employee.code() + ":" + event.type());
        });
        publisher.subscribe((event, employee, summary) -> notifications.incrementAndGet());

        Employee emp = new Employee("e1", "EMP-OBS", "Prueba Observer", "IT", "OFICINA_CENTRAL", "Dev", true);
        ClockEvent event = new ClockEvent("CLK-1", "e1", LocalDateTime.of(2026, 12, 7, 8, 0),
                ClockEventType.IN, ClockOrigin.KIOSK, "OFICINA_CENTRAL", "", Instant.now());
        DailyAttendanceSummary summary = new DailyAttendanceSummary(
                "e1", "EMP-OBS", "Prueba Observer", "OFICINA_CENTRAL",
                LocalDate.of(2026, 12, 7), "sch-1", "Oficina", ScheduleType.CONTINUOUS,
                PresenceStatus.PRESENT, List.of(), List.of(event), List.of(),
                420, 0, -420, 0, 0, false, false, false, List.of(), "ContinuousScheduleRule", ""
        );

        publisher.publish(event, emp, summary);

        assertEquals(2, notifications.get());
        assertEquals(List.of("EMP-OBS:IN"), receivedCodes);
    }

    @Test
    void decoratorPattern_addsAuditTrailWrappingUseCaseImplementation() {
        List<AuditEntry> capturedAudit = new ArrayList<>();
        AuditLogRepository inMemoryAudit = new AuditLogRepository() {
            @Override
            public AuditEntry append(AuditEntry entry) {
                capturedAudit.add(entry);
                return entry;
            }

            @Override
            public List<AuditEntry> findRecent(int limit) {
                return capturedAudit;
            }
        };

        ClockEvent fakeEvent = new ClockEvent("CLK-DEC", "e1", LocalDateTime.of(2026, 12, 7, 8, 1),
                ClockEventType.IN, ClockOrigin.WEB, "OFICINA_CENTRAL", "Demo", Instant.now());
        DailyAttendanceSummary fakeSummary = new DailyAttendanceSummary(
                "e1", "EMP-DEC", "Prueba Decorator", "OFICINA_CENTRAL",
                LocalDate.of(2026, 12, 7), "sch-1", "Oficina", ScheduleType.CONTINUOUS,
                PresenceStatus.PRESENT, List.of(), List.of(fakeEvent), List.of(),
                420, 0, -420, 0, 0, false, false, false, List.of(), "ContinuousScheduleRule", ""
        );

        RegisterClockEventUseCase stubCore = command ->
                new RegisterClockEventUseCase.ClockEventRegistrationResult(fakeEvent, fakeSummary);

        RegisterClockEventUseCase decorated = new AuditingRegisterClockEventDecorator(stubCore, inMemoryAudit);

        var result = decorated.register(new RegisterClockEventUseCase.RegisterClockCommand(
                "e1", ClockEventType.IN, fakeEvent.timestamp(), ClockOrigin.WEB, "Demo"
        ));

        assertEquals("CLK-DEC", result.event().id());
        assertEquals(1, capturedAudit.size());
        assertEquals("CLOCK_IN", capturedAudit.get(0).action());
        assertEquals("EMP-DEC", capturedAudit.get(0).actor());
        assertEquals("CLK-DEC", capturedAudit.get(0).entityId());
    }
}
