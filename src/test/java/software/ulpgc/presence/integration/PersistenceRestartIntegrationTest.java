package software.ulpgc.presence.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.presence.application.port.in.ManageEmployeesUseCase;
import software.ulpgc.presence.application.port.in.ManageSchedulesUseCase;
import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.infrastructure.config.AppConfig;
import software.ulpgc.presence.infrastructure.config.PresenceBackendApplication;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceRestartIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void backendRestart_preservesSchedulesEmployeesClocksIncidentsAndAuditLog() {
        Path dbFile = tempDir.resolve("test-presence.db");
        Path logDir = tempDir.resolve("events");
        LocalDate testDay = LocalDate.of(2026, 11, 16); // Lunes

        // 1. Primer arranque del backend (sin seeder para aislar la prueba)
        PresenceBackendApplication firstRun = new PresenceBackendApplication(
                new AppConfig(0, dbFile, logDir, false)
        );

        Employee employee = firstRun.manageEmployeesUseCase().createEmployee(
                new ManageEmployeesUseCase.CreateEmployeeCommand(
                        "EMP-PERSIST", "Persona Persistencia", "QA", "OFICINA_CENTRAL", "Tester", "test-suite"
                )
        );
        Schedule schedule = firstRun.manageSchedulesUseCase().createSchedule(
                new ManageSchedulesUseCase.SaveScheduleCommand(
                        "HOR-PERSIST", "Oficina Prueba Persistencia", "Horario corrido",
                        ScheduleType.CONTINUOUS, "OFICINA_CENTRAL",
                        EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                        List.of(new TimeSlot("Jornada", LocalTime.of(8, 0), LocalTime.of(15, 0), false)),
                        10, "test-suite"
                )
        );
        firstRun.manageSchedulesUseCase().assignSchedule(
                new ManageSchedulesUseCase.AssignScheduleCommand(
                        employee.id(), schedule.id(), testDay.minusDays(5), testDay.plusDays(5), "Asignación QA", "test-suite"
                )
        );

        // Fichaje con retraso de 20 min y salida normal
        firstRun.registerClockEventUseCase().register(new RegisterClockEventUseCase.RegisterClockCommand(
                employee.id(), ClockEventType.IN, testDay.atTime(8, 20), ClockOrigin.KIOSK, "Entrada con retraso"
        ));
        firstRun.registerClockEventUseCase().register(new RegisterClockEventUseCase.RegisterClockCommand(
                employee.id(), ClockEventType.OUT, testDay.atTime(15, 0), ClockOrigin.KIOSK, "Salida normal"
        ));

        firstRun.stop();

        // 2. Segundo arranque limpio del backend apuntando a la misma base de datos SQLite
        PresenceBackendApplication restartedRun = new PresenceBackendApplication(
                new AppConfig(0, dbFile, logDir, false)
        );
        try {
            assertEquals(1, restartedRun.manageEmployeesUseCase().listEmployees().size());
            assertEquals(1, restartedRun.manageSchedulesUseCase().listSchedules().size());

            DailyAttendanceSummary reloadedSummary = restartedRun.queryAttendanceUseCase()
                    .getDailySummary(employee.id(), testDay, testDay.atTime(18, 0));

            assertEquals(PresenceStatus.LATE, reloadedSummary.status());
            assertEquals(20, reloadedSummary.lateMinutes());
            assertEquals(400, reloadedSummary.workedMinutes());
            assertEquals(2, reloadedSummary.clockEvents().size());
            assertEquals(1, reloadedSummary.incidents().size());

            // Comprobar también el log append-only diario (data/events/2026/20261116.log)
            Path expectedLogFile = logDir.resolve("2026").resolve("20261116.log");
            assertTrue(Files.exists(expectedLogFile), "Debe existir el fichero diario append-only de fichajes");
            List<String> lines = Files.readAllLines(expectedLogFile);
            assertEquals(2, lines.size());

            // Comprobar trazabilidad en audit_log tras reinicio
            assertTrue(restartedRun.queryAuditLogUseCase().getRecentEntries(20).size() >= 5);
        } catch (Exception e) {
            fail("Error verificando persistencia tras reinicio: " + e.getMessage(), e);
        } finally {
            restartedRun.stop();
        }
    }
}
