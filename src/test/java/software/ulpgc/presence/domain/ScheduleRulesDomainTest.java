package software.ulpgc.presence.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.domain.rule.ScheduleRuleRegistry;
import software.ulpgc.presence.domain.service.AttendanceCalculator;

import java.time.*;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleRulesDomainTest {

    private AttendanceCalculator calculator;
    private Schedule officeSchedule;
    private Schedule restaurantSchedule;
    private Schedule hospitalSchedule;

    @BeforeEach
    void setUp() {
        calculator = new AttendanceCalculator(ScheduleRuleRegistry.withDefaultRules());

        officeSchedule = new Schedule(
                "sch-ofi", "HOR-OFI", "Oficina Corrido", "",
                ScheduleType.CONTINUOUS, "OFICINA_CENTRAL",
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new TimeSlot("Jornada continua", LocalTime.of(8, 0), LocalTime.of(15, 0), false)),
                10, true
        );

        restaurantSchedule = new Schedule(
                "sch-res", "HOR-RES", "Restaurante Partido", "",
                ScheduleType.SPLIT, "RESTAURANTE_ATLANTICO",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Mediodía", LocalTime.of(11, 0), LocalTime.of(15, 30), false),
                        new TimeSlot("Noche", LocalTime.of(19, 0), LocalTime.of(23, 30), false)
                ),
                10, true
        );

        hospitalSchedule = new Schedule(
                "sch-hos", "HOR-HOS", "Hospital Turnos/Guardias", "",
                ScheduleType.SHIFT_GUARD, "HOSPITAL_INSULAR",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Turno Mañana", LocalTime.of(8, 0), LocalTime.of(15, 0), false),
                        new TimeSlot("Turno Noche", LocalTime.of(22, 0), LocalTime.of(8, 0), true),
                        new TimeSlot("Guardia 24h", LocalTime.of(8, 0), LocalTime.of(8, 0), true)
                ),
                10, true
        );
    }

    @Test
    void continuousSchedule_onTimeEntryAndExit_isCompletedWithoutIncidents() {
        Employee emp = new Employee("e1", "EMP-1", "Test Oficina", "IT", "OFICINA_CENTRAL", "Dev", true);
        LocalDate monday = LocalDate.of(2026, 11, 16);
        List<ClockEvent> events = List.of(
                clock("c1", "e1", monday.atTime(8, 5), ClockEventType.IN),
                clock("c2", "e1", monday.atTime(15, 5), ClockEventType.OUT)
        );

        DailyAttendanceSummary summary = calculator.evaluateDay(
                emp, monday, officeSchedule, null, null,
                events, List.of(), List.of(), List.of(), monday.atTime(18, 0)
        );

        assertEquals(PresenceStatus.COMPLETED, summary.status());
        assertEquals(420, summary.expectedMinutes());
        assertEquals(420, summary.workedMinutes());
        assertEquals(0, summary.deviationMinutes());
        assertEquals(0, summary.lateMinutes());
        assertTrue(summary.incidents().isEmpty());
        assertEquals("ContinuousScheduleRule", summary.ruleApplied());
    }

    @Test
    void continuousSchedule_lateArrivalAndEarlyDeparture_detectsBothIncidents() {
        Employee emp = new Employee("e1", "EMP-1", "Test Oficina", "IT", "OFICINA_CENTRAL", "Dev", true);
        LocalDate monday = LocalDate.of(2026, 11, 16);
        List<ClockEvent> events = List.of(
                clock("c1", "e1", monday.atTime(8, 25), ClockEventType.IN),
                clock("c2", "e1", monday.atTime(14, 30), ClockEventType.OUT)
        );

        DailyAttendanceSummary summary = calculator.evaluateDay(
                emp, monday, officeSchedule, null, null,
                events, List.of(), List.of(), List.of(), monday.atTime(18, 0)
        );

        assertEquals(PresenceStatus.INCIDENT, summary.status());
        assertEquals(25, summary.lateMinutes());
        assertEquals(30, summary.earlyDepartureMinutes());
        assertEquals(365, summary.workedMinutes());
        assertEquals(-55, summary.deviationMinutes());
        assertEquals(2, summary.incidents().size());
        assertTrue(summary.incidents().stream().anyMatch(i -> i.type() == IncidentType.LATE_ARRIVAL));
        assertTrue(summary.incidents().stream().anyMatch(i -> i.type() == IncidentType.EARLY_DEPARTURE));
    }

    @Test
    void splitSchedule_excludesMiddayBreakAndEvaluatesBothBlocksIndependently() {
        Employee emp = new Employee("e2", "EMP-2", "Test Restaurante", "Sala", "RESTAURANTE_ATLANTICO", "Camarero", true);
        LocalDate tuesday = LocalDate.of(2026, 11, 17);
        List<ClockEvent> events = List.of(
                clock("c1", "e2", tuesday.atTime(11, 0), ClockEventType.IN),
                clock("c2", "e2", tuesday.atTime(15, 30), ClockEventType.OUT),
                clock("c3", "e2", tuesday.atTime(19, 20), ClockEventType.IN), // 20 min retraso en tarde
                clock("c4", "e2", tuesday.atTime(23, 30), ClockEventType.OUT)
        );

        DailyAttendanceSummary summary = calculator.evaluateDay(
                emp, tuesday, restaurantSchedule, null, null,
                events, List.of(), List.of(), List.of(), tuesday.plusDays(1).atTime(9, 0)
        );

        assertEquals(PresenceStatus.LATE, summary.status());
        assertEquals(540, summary.expectedMinutes());
        assertEquals(520, summary.workedMinutes()); // 270 + 250, pausa 15:30-19:20 no computada
        assertEquals(20, summary.lateMinutes());
        assertEquals("SplitScheduleRule", summary.ruleApplied());
        assertEquals(1, summary.incidents().size());
        assertEquals(IncidentType.LATE_ARRIVAL, summary.incidents().get(0).type());
    }

    @Test
    void shiftGuardSchedule_overnight24hGuardCrossesMidnightAndRecommendsRest() {
        Employee emp = new Employee("e3", "EMP-3", "Test Hospital", "Urgencias", "HOSPITAL_INSULAR", "Médico", true);
        LocalDate wednesday = LocalDate.of(2026, 11, 18);
        ShiftException guard24h = new ShiftException(
                "exc-1", "e3", wednesday, ShiftExceptionType.GUARD_DUTY,
                new TimeSlot("Guardia 24h", LocalTime.of(8, 0), LocalTime.of(8, 0), true),
                "Guardia Urgencias"
        );
        Holiday holiday = new Holiday("hol-1", wednesday, "Festivo Local", "ALL");

        List<ClockEvent> dayEvents = List.of(clock("c1", "e3", wednesday.atTime(8, 0), ClockEventType.IN));
        List<ClockEvent> nextDayEvents = List.of(clock("c2", "e3", wednesday.plusDays(1).atTime(8, 5), ClockEventType.OUT));

        DailyAttendanceSummary summary = calculator.evaluateDay(
                emp, wednesday, hospitalSchedule, guard24h, holiday,
                dayEvents, List.of(), nextDayEvents, List.of(), wednesday.plusDays(1).atTime(12, 0)
        );

        assertEquals(PresenceStatus.COMPLETED, summary.status());
        assertEquals(1440, summary.expectedMinutes());
        assertEquals(1445, summary.workedMinutes());
        assertTrue(summary.guardDuty());
        assertTrue(summary.postGuardRestRecommended());
        assertTrue(summary.holidayWorked());
        assertEquals("ShiftGuardScheduleRule", summary.ruleApplied());
    }

    @Test
    void officeHoliday_returnsHolidayStatusWithoutAbsenceIncident() {
        Employee emp = new Employee("e1", "EMP-1", "Test Oficina", "IT", "OFICINA_CENTRAL", "Dev", true);
        LocalDate holidayDate = LocalDate.of(2026, 12, 8);
        Holiday holiday = new Holiday("hol-1", holidayDate, "Inmaculada Concepción", "ALL");

        DailyAttendanceSummary summary = calculator.evaluateDay(
                emp, holidayDate, officeSchedule, null, holiday,
                List.of(), List.of(), List.of(), List.of(), holidayDate.atTime(18, 0)
        );

        assertEquals(PresenceStatus.HOLIDAY, summary.status());
        assertEquals(0, summary.expectedMinutes());
        assertTrue(summary.incidents().isEmpty());
    }

    @Test
    void splitSchedule_rejectsOverlappingTimeSlots() {
        assertThrows(InvalidDataException.class, () -> new Schedule(
                "sch-bad", "BAD", "Solapado", "",
                ScheduleType.SPLIT, "RESTAURANTE",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Mañana", LocalTime.of(10, 0), LocalTime.of(15, 0), false),
                        new TimeSlot("Tarde", LocalTime.of(14, 30), LocalTime.of(20, 0), false)
                ),
                10, true
        ));
    }

    private ClockEvent clock(String id, String empId, LocalDateTime ts, ClockEventType type) {
        return new ClockEvent(id, empId, ts, type, ClockOrigin.KIOSK, "TEST", "", Instant.now());
    }
}
