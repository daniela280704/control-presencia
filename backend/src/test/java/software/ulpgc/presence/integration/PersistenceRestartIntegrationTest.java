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
        LocalDate testDay = LocalDate.of(2026, 11, 16); // Monday

        // 1. First backend startup (without seeder to isolate the test)
        PresenceBackendApplication firstRun = new PresenceBackendApplication(
                new AppConfig(0, dbFile, logDir, false)
        );

        Employee employee = firstRun.manageEmployeesUseCase().createEmployee(
                new ManageEmployeesUseCase.CreateEmployeeCommand(
                        "EMP-PERSIST", "Persistence Person", "QA", "CENTRAL_OFFICE", "Tester", "test-suite"
                )
        );
        Schedule schedule = firstRun.manageSchedulesUseCase().createSchedule(
                new ManageSchedulesUseCase.SaveScheduleCommand(
                        "SCH-PERSIST", "Office Persistence Test", "Continuous shift",
                        ScheduleType.CONTINUOUS, "CENTRAL_OFFICE",
                        EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                        List.of(new TimeSlot("Workday", LocalTime.of(8, 0), LocalTime.of(15, 0), false)),
                        10, "test-suite"
                )
        );
        firstRun.manageSchedulesUseCase().assignSchedule(
                new ManageSchedulesUseCase.AssignScheduleCommand(
                        employee.id(), schedule.id(), testDay.minusDays(5), testDay.plusDays(5), "QA assignment", "test-suite"
                )
        );

        // Clock-in with 20 min delay and normal clock-out
        firstRun.registerClockEventUseCase().register(new RegisterClockEventUseCase.RegisterClockCommand(
                employee.id(), ClockEventType.IN, testDay.atTime(8, 20), ClockOrigin.KIOSK, "Late arrival clock-in"
        ));
        firstRun.registerClockEventUseCase().register(new RegisterClockEventUseCase.RegisterClockCommand(
                employee.id(), ClockEventType.OUT, testDay.atTime(15, 0), ClockOrigin.KIOSK, "Normal clock-out"
        ));

        firstRun.stop();

        // 2. Second clean backend startup pointing to the same SQLite database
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

            // Also check the daily append-only log (data/events/2026/20261116.log)
            Path expectedLogFile = logDir.resolve("2026").resolve("20261116.log");
            assertTrue(Files.exists(expectedLogFile), "Daily append-only clock event log file must exist");
            List<String> lines = Files.readAllLines(expectedLogFile);
            assertEquals(2, lines.size());

            // Verify traceability in audit_log after restart
            assertTrue(restartedRun.queryAuditLogUseCase().getRecentEntries(20).size() >= 5);
        } catch (Exception e) {
            fail("Error verifying persistence after restart: " + e.getMessage(), e);
        } finally {
            restartedRun.stop();
        }
    }
}
