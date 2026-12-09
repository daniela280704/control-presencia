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
 * Carga inicial idempotente de datos ficticios (sin datos personales reales)
 * con los tres casos obligatorios: oficina corrido, restaurante partido y hospital turnos/guardias.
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

        // 1. Tres horarios de referencia (corrido, partido, turnos/guardias)
        Schedule officeSchedule = new Schedule(
                "sch-oficina-corrido",
                "HOR-OFI-01",
                "Oficina - Jornada Continua",
                "Horario corrido estándar de lunes a viernes de 08:00 a 15:00 (7h) con 10 min de cortesía.",
                ScheduleType.CONTINUOUS,
                "OFICINA_CENTRAL",
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new TimeSlot("Jornada continua", LocalTime.of(8, 0), LocalTime.of(15, 0), false)),
                10,
                true
        );

        Schedule restaurantSchedule = new Schedule(
                "sch-restaurante-partido",
                "HOR-RES-01",
                "Restaurante - Horario Partido",
                "Servicio de almuerzo (11:00-15:30) y cena (19:00-23:30) con pausa intermedia no computable.",
                ScheduleType.SPLIT,
                "RESTAURANTE_ATLANTICO",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Servicio mediodía", LocalTime.of(11, 0), LocalTime.of(15, 30), false),
                        new TimeSlot("Servicio noche", LocalTime.of(19, 0), LocalTime.of(23, 30), false)
                ),
                10,
                true
        );

        Schedule hospitalSchedule = new Schedule(
                "sch-hospital-turnos",
                "HOR-HOS-01",
                "Hospital - Turnos Rotatorios y Guardias",
                "Cobertura continua 24/7 con turnos Mañana, Tarde, Noche (cruza medianoche) y Guardia 24h.",
                ScheduleType.SHIFT_GUARD,
                "HOSPITAL_INSULAR",
                EnumSet.allOf(DayOfWeek.class),
                List.of(
                        new TimeSlot("Turno Mañana", LocalTime.of(8, 0), LocalTime.of(15, 0), false),
                        new TimeSlot("Turno Tarde", LocalTime.of(15, 0), LocalTime.of(22, 0), false),
                        new TimeSlot("Turno Noche", LocalTime.of(22, 0), LocalTime.of(8, 0), true),
                        new TimeSlot("Guardia 24h", LocalTime.of(8, 0), LocalTime.of(8, 0), true)
                ),
                10,
                true
        );

        scheduleRepository.save(officeSchedule);
        scheduleRepository.save(restaurantSchedule);
        scheduleRepository.save(hospitalSchedule);

        // 2. Empleados ficticios de prueba (sin datos personales reales)
        List<Employee> employees = List.of(
                new Employee("emp-oficina-01", "EMP-101", "Lucía Vega (Demo)", "Administración", "OFICINA_CENTRAL", "Analista", true),
                new Employee("emp-oficina-02", "EMP-102", "Mateo Suárez (Demo)", "Ingeniería", "OFICINA_CENTRAL", "Desarrollador", true),
                new Employee("emp-rest-01", "EMP-201", "Sofía Martín (Demo)", "Sala", "RESTAURANTE_ATLANTICO", "Jefa de Sala", true),
                new Employee("emp-rest-02", "EMP-202", "Hugo Cabrera (Demo)", "Cocina", "RESTAURANTE_ATLANTICO", "Cocinero", true),
                new Employee("emp-hosp-01", "EMP-301", "Dra. Elena Navarro (Demo)", "Urgencias", "HOSPITAL_INSULAR", "Médica Adjunta", true),
                new Employee("emp-hosp-02", "EMP-302", "Enf. Carlos Santana (Demo)", "UCI", "HOSPITAL_INSULAR", "Enfermero", true),
                new Employee("emp-sin-horario", "EMP-999", "Alex Prueba Sin Horario", "Pruebas QA", "OFICINA_CENTRAL", "Pendiente asignación", true)
        );
        employees.forEach(employeeRepository::save);

        // 3. Asignaciones de horarios por periodo
        assignmentRepository.save(new ScheduleAssignment("asn-101", "emp-oficina-01", officeSchedule.id(), yearStart, yearEnd, "Contrato indefinido jornada continua"));
        assignmentRepository.save(new ScheduleAssignment("asn-102", "emp-oficina-02", officeSchedule.id(), yearStart, yearEnd, "Contrato indefinido jornada continua"));
        assignmentRepository.save(new ScheduleAssignment("asn-201", "emp-rest-01", restaurantSchedule.id(), yearStart, yearEnd, "Turno partido restaurante"));
        assignmentRepository.save(new ScheduleAssignment("asn-202", "emp-rest-02", restaurantSchedule.id(), yearStart, yearEnd, "Turno partido cocina"));
        assignmentRepository.save(new ScheduleAssignment("asn-301", "emp-hosp-01", hospitalSchedule.id(), yearStart, yearEnd, "Cuadrante Urgencias 24/7"));
        assignmentRepository.save(new ScheduleAssignment("asn-302", "emp-hosp-02", hospitalSchedule.id(), yearStart, yearEnd, "Cuadrante UCI 24/7"));

        // 4. Calendario de festivos por centro de trabajo (Idea propia)
        holidayRepository.save(new Holiday("hol-001", LocalDate.of(today.getYear(), 12, 8), "Inmaculada Concepción", Holiday.ALL_CENTERS));
        holidayRepository.save(new Holiday("hol-002", LocalDate.of(today.getYear(), 12, 25), "Navidad", Holiday.ALL_CENTERS));
        holidayRepository.save(new Holiday("hol-003", LocalDate.of(today.getYear(), 6, 24), "Fiesta Local Las Palmas", "OFICINA_CENTRAL"));

        // 5. Turnos especiales y guardias en Hospital
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-guard",
                "emp-hosp-01",
                yesterday,
                ShiftExceptionType.GUARD_DUTY,
                new TimeSlot("Guardia 24h Urgencias", LocalTime.of(8, 0), LocalTime.of(8, 0), true),
                "Guardia presencial de 24h en Urgencias"
        ));
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-rest",
                "emp-hosp-01",
                today,
                ShiftExceptionType.REST_COMPENSATION,
                null,
                "Saliente de guardia 24h"
        ));
        shiftExceptionRepository.save(new ShiftException(
                "exc-hosp-night",
                "emp-hosp-02",
                yesterday,
                ShiftExceptionType.SHIFT_OVERRIDE,
                new TimeSlot("Turno Noche UCI", LocalTime.of(22, 0), LocalTime.of(8, 0), true),
                "Turno nocturno rotatorio en UCI"
        ));

        // 6. Fichajes de ejemplo que demuestran los 3 tipos de horario e incidencias
        // Oficina - Caso correcto último día laborable
        seedClock("emp-oficina-01", ClockEventType.IN, lastOfficeWorkday.atTime(8, 2), ClockOrigin.KIOSK, "Entrada puntual oficina");
        seedClock("emp-oficina-01", ClockEventType.OUT, lastOfficeWorkday.atTime(15, 4), ClockOrigin.KIOSK, "Salida jornada completa");
        // Oficina - Retraso + salida anticipada último día laborable
        seedClock("emp-oficina-02", ClockEventType.IN, lastOfficeWorkday.atTime(8, 25), ClockOrigin.WEB, "Retraso por tráfico");
        seedClock("emp-oficina-02", ClockEventType.OUT, lastOfficeWorkday.atTime(14, 30), ClockOrigin.WEB, "Salida temprana cita médica");

        // Restaurante - Horario partido completo ayer (2 tramos)
        seedClock("emp-rest-01", ClockEventType.IN, yesterday.atTime(11, 1), ClockOrigin.TERMINAL, "Inicio servicio mediodía");
        seedClock("emp-rest-01", ClockEventType.OUT, yesterday.atTime(15, 32), ClockOrigin.TERMINAL, "Fin servicio mediodía");
        seedClock("emp-rest-01", ClockEventType.IN, yesterday.atTime(19, 3), ClockOrigin.TERMINAL, "Inicio servicio noche");
        seedClock("emp-rest-01", ClockEventType.OUT, yesterday.atTime(23, 34), ClockOrigin.TERMINAL, "Cierre restaurante");

        // Restaurante - Horario partido con retraso en turno tarde ayer
        seedClock("emp-rest-02", ClockEventType.IN, yesterday.atTime(11, 0), ClockOrigin.TERMINAL, "Entrada mediodía");
        seedClock("emp-rest-02", ClockEventType.OUT, yesterday.atTime(15, 30), ClockOrigin.TERMINAL, "Salida mediodía");
        seedClock("emp-rest-02", ClockEventType.IN, yesterday.atTime(19, 24), ClockOrigin.TERMINAL, "Retraso en turno de noche");
        seedClock("emp-rest-02", ClockEventType.OUT, yesterday.atTime(23, 30), ClockOrigin.TERMINAL, "Cierre cocina");

        // Hospital - Guardia 24h (ayer 08:00 -> hoy 08:02)
        seedClock("emp-hosp-01", ClockEventType.IN, yesterday.atTime(8, 0), ClockOrigin.KIOSK, "Inicio guardia 24h Urgencias");
        seedClock("emp-hosp-01", ClockEventType.OUT, today.atTime(8, 2), ClockOrigin.KIOSK, "Relevo guardia 24h");

        // Hospital - Turno Noche cruzando medianoche (ayer 22:00 -> hoy 08:05)
        seedClock("emp-hosp-02", ClockEventType.IN, yesterday.atTime(21, 58), ClockOrigin.KIOSK, "Inicio turno noche UCI");
        seedClock("emp-hosp-02", ClockEventType.OUT, today.atTime(8, 5), ClockOrigin.KIOSK, "Fin turno noche UCI");

        // Hoy: fichajes en curso para ver tablero de presencia actual
        seedClock("emp-oficina-01", ClockEventType.IN, today.atTime(8, 4), ClockOrigin.KIOSK, "Entrada jornada hoy");
        seedClock("emp-oficina-02", ClockEventType.IN, today.atTime(8, 22), ClockOrigin.WEB, "Entrada tardía hoy");
        seedClock("emp-rest-01", ClockEventType.IN, today.atTime(11, 2), ClockOrigin.TERMINAL, "Entrada mediodía hoy");
        seedClock("emp-rest-01", ClockEventType.OUT, today.atTime(15, 30), ClockOrigin.TERMINAL, "Salida mediodía hoy");

        // Fuerza la sincronización de incidencias del último día laborable, ayer y hoy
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
                "Cargados 3 horarios (corrido, partido, turnos/guardias), 7 personas de prueba, festivos y fichajes iniciales."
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
