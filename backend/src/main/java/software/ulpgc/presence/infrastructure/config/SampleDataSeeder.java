package software.ulpgc.presence.infrastructure.config;

import software.ulpgc.presence.application.port.in.QueryAttendanceUseCase;
import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.application.port.out.*;
import software.ulpgc.presence.domain.model.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Idempotent initial seeder of fictional demo data (no real personal data)
 * covering the three required scenarios: office continuous shift, restaurant split shift,
 * and hospital rotating shifts / on-call guards.
 */
public class SampleDataSeeder {

    private final EmployeeRepository employeeRepository;
    private final ScheduleRepository scheduleRepository;
    private final ScheduleAssignmentRepository assignmentRepository;
    private final ShiftExceptionRepository shiftExceptionRepository;
    private final HolidayRepository holidayRepository;
    private final AuditLogRepository auditLogRepository;
    private final RegisterClockEventUseCase registerClockEventUseCase;
    private final QueryAttendanceUseCase queryAttendanceUseCase;

    public SampleDataSeeder(
            EmployeeRepository employeeRepository,
            ScheduleRepository scheduleRepository,
            ScheduleAssignmentRepository assignmentRepository,
            ShiftExceptionRepository shiftExceptionRepository,
            HolidayRepository holidayRepository,
            AuditLogRepository auditLogRepository,
            RegisterClockEventUseCase registerClockEventUseCase,
            QueryAttendanceUseCase queryAttendanceUseCase
    ) {
        this.employeeRepository = employeeRepository;
        this.scheduleRepository = scheduleRepository;
        this.assignmentRepository = assignmentRepository;
        this.shiftExceptionRepository = shiftExceptionRepository;
        this.holidayRepository = holidayRepository;
        this.auditLogRepository = auditLogRepository;
        this.registerClockEventUseCase = registerClockEventUseCase;
        this.queryAttendanceUseCase = queryAttendanceUseCase;
    }

    public void seedIfEmpty() {
        if (!employeeRepository.findAll().isEmpty()) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate lastOfficeWorkday = previousWeekday(today);
        LocalDate yearStart = today.minusMonths(6);
        LocalDate yearEnd = today.plusMonths(6);

        // 1. Three reference schedules (continuous, split, rotating shifts / guards)
        Schedule officeSchedule = new Schedule(
                "sch-office-continuous",
                "SCH-OFF-01",
                "Office - Continuous Shift",
                "Standard continuous shift Monday to Friday from 08:00 to 15:00 (7h) with 10 min grace period.",
                ScheduleType.CONTINUOUS,
                "CENTRAL_OFFICE",
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new TimeSlot("Continuous shift", LocalTime.of(8, 0), LocalTime.of(15, 0), false)),
                10,
                true
        );

        Schedule restaurantSchedule = new Schedule(
                "sch-restaurant-split",
                "SCH-RES-01",
                "Restaurant - Split Shift",
                "Lunch service (11:00-15:30) and dinner service (19:00-23:30) with an unpaid mid-day break.",
                ScheduleType.SPLIT,
                "ATLANTIC_RESTAURANT",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Midday service", LocalTime.of(11, 0), LocalTime.of(15, 30), false),
                        new TimeSlot("Evening service", LocalTime.of(19, 0), LocalTime.of(23, 30), false)
                ),
                10,
                true
        );

        Schedule hospitalSchedule = new Schedule(
                "sch-hospital-shifts",
                "SCH-HOS-01",
                "Hospital - Rotating Shifts & On-Call Guards",
                "Continuous 24/7 coverage with Morning, Afternoon, Night (crosses midnight), and 24h On-Call Guard shifts.",
                ScheduleType.SHIFT_GUARD,
                "INSULAR_HOSPITAL",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Morning Shift", LocalTime.of(8, 0), LocalTime.of(15, 0), false),
                        new TimeSlot("Afternoon Shift", LocalTime.of(15, 0), LocalTime.of(22, 0), false),
                        new TimeSlot("Night Shift", LocalTime.of(22, 0), LocalTime.of(8, 0), true),
                        new TimeSlot("24h On-Call Guard", LocalTime.of(8, 0), LocalTime.of(8, 0), true)
                ),
                10,
                true
        );

        scheduleRepository.save(officeSchedule);
        scheduleRepository.save(restaurantSchedule);
        scheduleRepository.save(hospitalSchedule);

        // 2. Fictional demo employees (no real personal data)
        List<Employee> employees = List.of(
                new Employee("emp-office-01", "EMP-101", "Alice Reed (Demo)", "Administration", "CENTRAL_OFFICE", "Analyst", true),
                new Employee("emp-office-02", "EMP-102", "Mark Brooks (Demo)", "Engineering", "CENTRAL_OFFICE", "Developer", true),
                new Employee("emp-rest-01", "EMP-201", "Sofia Clark (Demo)", "Dining Room", "ATLANTIC_RESTAURANT", "Floor Manager", true),
                new Employee("emp-rest-02", "EMP-202", "Hugo Grant (Demo)", "Kitchen", "ATLANTIC_RESTAURANT", "Chef", true),
                new Employee("emp-hosp-01", "EMP-301", "Dr. Elena Morris (Demo)", "Emergency", "INSULAR_HOSPITAL", "Attending Physician", true),
                new Employee("emp-hosp-02", "EMP-302", "Nurse Carlos Vega (Demo)", "ICU", "INSULAR_HOSPITAL", "Nurse", true),
                new Employee("emp-unassigned", "EMP-999", "Alex Demo Unassigned", "QA Testing", "CENTRAL_OFFICE", "Pending assignment", true)
        );
        employees.forEach(employeeRepository::save);

        // 3. Period-based schedule assignments
        assignmentRepository.save(new ScheduleAssignment("asn-101", "emp-office-01", officeSchedule.id(), yearStart, yearEnd, "Permanent contract continuous shift"));
        assignmentRepository.save(new ScheduleAssignment("asn-102", "emp-office-02", officeSchedule.id(), yearStart, yearEnd, "Permanent contract continuous shift"));
        assignmentRepository.save(new ScheduleAssignment("asn-201", "emp-rest-01", restaurantSchedule.id(), yearStart, yearEnd, "Restaurant split shift"));
        assignmentRepository.save(new ScheduleAssignment("asn-202", "emp-rest-02", restaurantSchedule.id(), yearStart, yearEnd, "Kitchen split shift"));
        assignmentRepository.save(new ScheduleAssignment("asn-301", "emp-hosp-01", hospitalSchedule.id(), yearStart, yearEnd, "Emergency 24/7 roster"));
        assignmentRepository.save(new ScheduleAssignment("asn-302", "emp-hosp-02", hospitalSchedule.id(), yearStart, yearEnd, "ICU 24/7 roster"));

        // 4. Holiday calendar per work center
        holidayRepository.save(new Holiday("hol-001", LocalDate.of(today.getYear(), 12, 8), "National Winter Holiday", Holiday.ALL_CENTERS));
        holidayRepository.save(new Holiday("hol-002", LocalDate.of(today.getYear(), 12, 25), "Christmas Day", Holiday.ALL_CENTERS));
        holidayRepository.save(new Holiday("hol-003", LocalDate.of(today.getYear(), 6, 24), "Local City Holiday", "CENTRAL_OFFICE"));

        // 5. Special shifts and on-call guards at the Hospital
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-guard",
                "emp-hosp-01",
                yesterday,
                ShiftExceptionType.GUARD_DUTY,
                new TimeSlot("24h ER Guard", LocalTime.of(8, 0), LocalTime.of(8, 0), true),
                "On-site 24h Emergency Room guard duty"
        ));
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-rest",
                "emp-hosp-01",
                today,
                ShiftExceptionType.REST_COMPENSATION,
                null,
                "Post-guard 24h rest day"
        ));
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-night",
                "emp-hosp-02",
                yesterday,
                ShiftExceptionType.SHIFT_OVERRIDE,
                new TimeSlot("ICU Night Shift", LocalTime.of(22, 0), LocalTime.of(8, 0), true),
                "Rotating ICU night shift"
        ));

        // 6. Sample clock events illustrating all 3 schedule types and incidents
        // Office - On-time case on last workday
        seedClock("emp-office-01", ClockEventType.IN, lastOfficeWorkday.atTime(8, 2), ClockOrigin.KIOSK, "On-time office clock-in");
        seedClock("emp-office-01", ClockEventType.OUT, lastOfficeWorkday.atTime(15, 4), ClockOrigin.KIOSK, "Full shift clock-out");
        // Office - Late arrival + early departure on last workday
        seedClock("emp-office-02", ClockEventType.IN, lastOfficeWorkday.atTime(8, 25), ClockOrigin.WEB, "Traffic delay");
        seedClock("emp-office-02", ClockEventType.OUT, lastOfficeWorkday.atTime(14, 30), ClockOrigin.WEB, "Early departure for medical appointment");

        // Restaurant - Complete split shift yesterday (2 slots)
        seedClock("emp-rest-01", ClockEventType.IN, yesterday.atTime(11, 1), ClockOrigin.TERMINAL, "Midday service start");
        seedClock("emp-rest-01", ClockEventType.OUT, yesterday.atTime(15, 32), ClockOrigin.TERMINAL, "Midday service end");
        seedClock("emp-rest-01", ClockEventType.IN, yesterday.atTime(19, 3), ClockOrigin.TERMINAL, "Evening service start");
        seedClock("emp-rest-01", ClockEventType.OUT, yesterday.atTime(23, 34), ClockOrigin.TERMINAL, "Restaurant closing");

        // Restaurant - Split shift with late arrival in evening slot yesterday
        seedClock("emp-rest-02", ClockEventType.IN, yesterday.atTime(11, 0), ClockOrigin.TERMINAL, "Midday clock-in");
        seedClock("emp-rest-02", ClockEventType.OUT, yesterday.atTime(15, 30), ClockOrigin.TERMINAL, "Midday clock-out");
        seedClock("emp-rest-02", ClockEventType.IN, yesterday.atTime(19, 24), ClockOrigin.TERMINAL, "Late arrival for evening shift");
        seedClock("emp-rest-02", ClockEventType.OUT, yesterday.atTime(23, 30), ClockOrigin.TERMINAL, "Kitchen closing");

        // Hospital - 24h On-Call Guard (yesterday 08:00 -> today 08:02)
        seedClock("emp-hosp-01", ClockEventType.IN, yesterday.atTime(8, 0), ClockOrigin.KIOSK, "24h ER guard duty start");
        seedClock("emp-hosp-01", ClockEventType.OUT, today.atTime(8, 2), ClockOrigin.KIOSK, "24h guard duty handover");

        // Hospital - Night shift crossing midnight (yesterday 22:00 -> today 08:05)
        seedClock("emp-hosp-02", ClockEventType.IN, yesterday.atTime(21, 58), ClockOrigin.KIOSK, "ICU night shift start");
        seedClock("emp-hosp-02", ClockEventType.OUT, today.atTime(8, 5), ClockOrigin.KIOSK, "ICU night shift end");

        // Today: ongoing clock events to populate the live presence board
        seedClock("emp-office-01", ClockEventType.IN, today.atTime(8, 4), ClockOrigin.KIOSK, "Today's shift clock-in");
        seedClock("emp-office-02", ClockEventType.IN, today.atTime(8, 22), ClockOrigin.WEB, "Today's late clock-in");
        seedClock("emp-rest-01", ClockEventType.IN, today.atTime(11, 2), ClockOrigin.TERMINAL, "Today's midday clock-in");
        seedClock("emp-rest-01", ClockEventType.OUT, today.atTime(15, 30), ClockOrigin.TERMINAL, "Today's midday clock-out");

        // Force incident synchronization for last workday, yesterday, and today
        queryAttendanceUseCase.getCurrentPresenceBoard(lastOfficeWorkday, lastOfficeWorkday.plusDays(1).atTime(12, 0));
        queryAttendanceUseCase.getCurrentPresenceBoard(yesterday, yesterday.plusDays(1).atTime(12, 0));
        queryAttendanceUseCase.getCurrentPresenceBoard(today, today.atTime(12, 0));

        auditLogRepository.append(new AuditEntry(
                "AUD-SEED-001",
                Instant.now(),
                "system-seeder",
                "SEED_SAMPLE_DATA",
                "SYSTEM",
                "INITIAL",
                "Loaded 3 schedules (continuous, split, shifts/guards), 7 demo employees, holidays, and initial clock events."
        ));
    }

    private LocalDate previousWeekday(LocalDate date) {
        LocalDate d = date.minusDays(1);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.minusDays(1);
        }
        return d;
    }

    private void seedClock(
            String employeeId,
            ClockEventType type,
            java.time.LocalDateTime timestamp,
            ClockOrigin origin,
            String notes
    ) {
        registerClockEventUseCase.register(new RegisterClockEventUseCase.RegisterClockCommand(
                employeeId, type, timestamp, origin, notes
        ));
    }
}
