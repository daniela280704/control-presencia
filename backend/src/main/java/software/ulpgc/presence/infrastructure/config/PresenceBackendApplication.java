package software.ulpgc.presence.infrastructure.config;

import software.ulpgc.presence.application.port.in.*;
import software.ulpgc.presence.application.service.*;
import software.ulpgc.presence.domain.rule.ScheduleRuleRegistry;
import software.ulpgc.presence.domain.service.AttendanceCalculator;
import software.ulpgc.presence.infrastructure.adapter.in.http.*;
import software.ulpgc.presence.infrastructure.adapter.out.persistence.file.DailyLogFileEventStore;
import software.ulpgc.presence.infrastructure.adapter.out.persistence.sqlite.*;

/**
 * Composition Root que ensambla la arquitectura hexagonal:
 * adaptadores de salida -> casos de uso -> adaptadores de entrada HTTP.
 */
public class PresenceBackendApplication {

    private final AppConfig config;
    private final PresenceHttpServer httpServer;

    private final RegisterClockEventUseCase registerClockEventUseCase;
    private final QueryAttendanceUseCase queryAttendanceUseCase;
    private final ManageSchedulesUseCase manageSchedulesUseCase;
    private final ManageEmployeesUseCase manageEmployeesUseCase;
    private final ManageIncidentsUseCase manageIncidentsUseCase;
    private final ManageHolidaysUseCase manageHolidaysUseCase;
    private final QueryAuditLogUseCase queryAuditLogUseCase;

    public PresenceBackendApplication(AppConfig config) {
        this.config = config;

        // 1. Adaptadores de salida (Persistencia SQLite + Log de eventos diario)
        SqliteConnectionProvider connectionProvider = new SqliteConnectionProvider(config.databasePath());
        new SqliteSchemaInitializer(connectionProvider).initialize();

        var employeeRepository = new SqliteEmployeeRepository(connectionProvider);
        var scheduleRepository = new SqliteScheduleRepository(connectionProvider);
        var assignmentRepository = new SqliteScheduleAssignmentRepository(connectionProvider);
        var shiftExceptionRepository = new SqliteShiftExceptionRepository(connectionProvider);
        var holidayRepository = new SqliteHolidayRepository(connectionProvider);
        var clockEventRepository = new SqliteClockEventRepository(connectionProvider);
        var incidentRepository = new SqliteIncidentRepository(connectionProvider);
        var auditLogRepository = new SqliteAuditLogRepository(connectionProvider);
        var fileEventStore = new DailyLogFileEventStore(config.eventLogDirectory());

        // 2. Dominio (Reglas explícitas y calculador puro)
        var ruleRegistry = ScheduleRuleRegistry.withDefaultRules();
        var attendanceCalculator = new AttendanceCalculator(ruleRegistry);

        // 3. Servicios de aplicación (Casos de uso)
        var queryAttendanceService = new QueryAttendanceService(
                employeeRepository,
                scheduleRepository,
                assignmentRepository,
                shiftExceptionRepository,
                holidayRepository,
                clockEventRepository,
                incidentRepository,
                attendanceCalculator
        );
        this.queryAttendanceUseCase = queryAttendanceService;

        // Patrón Observer: desacopla los suscriptores de eventos de fichaje (p. ej. log diario append-only)
        var clockEventPublisher = new ClockEventPublisher();
        clockEventPublisher.subscribe(new FileLogClockEventObserver(fileEventStore));

        // Patrón Decorator: añade trazabilidad de auditoría envolviendo el caso de uso principal (SRP)
        RegisterClockEventUseCase coreRegisterClockUseCase = new RegisterClockEventService(
                employeeRepository,
                assignmentRepository,
                shiftExceptionRepository,
                clockEventRepository,
                clockEventPublisher,
                queryAttendanceService
        );
        this.registerClockEventUseCase = new AuditingRegisterClockEventDecorator(
                coreRegisterClockUseCase,
                auditLogRepository
        );
        this.manageSchedulesUseCase = new ManageSchedulesService(
                scheduleRepository,
                assignmentRepository,
                shiftExceptionRepository,
                employeeRepository,
                auditLogRepository
        );
        this.manageEmployeesUseCase = new ManageEmployeesService(employeeRepository, auditLogRepository);
        this.manageIncidentsUseCase = new ManageIncidentsService(incidentRepository, auditLogRepository);
        this.manageHolidaysUseCase = new ManageHolidaysService(holidayRepository, auditLogRepository);
        this.queryAuditLogUseCase = new QueryAuditLogService(auditLogRepository);

        // 4. Carga de datos de ejemplo si está habilitada y la BD está vacía
        if (config.seedSampleData()) {
            new SampleDataSeeder(
                    employeeRepository,
                    scheduleRepository,
                    assignmentRepository,
                    shiftExceptionRepository,
                    holidayRepository,
                    auditLogRepository,
                    registerClockEventUseCase,
                    queryAttendanceUseCase
            ).seedIfEmpty();
        }

        // 5. Adaptadores de entrada HTTP (Controladores + Servidor)
        this.httpServer = new PresenceHttpServer(
                new ClockController(registerClockEventUseCase, queryAttendanceUseCase),
                new AttendanceQueryController(queryAttendanceUseCase),
                new ScheduleController(manageSchedulesUseCase),
                new EmployeeController(manageEmployeesUseCase),
                new IncidentController(manageIncidentsUseCase),
                new HolidayController(manageHolidaysUseCase),
                new AuditController(queryAuditLogUseCase)
        );
    }

    public int start() {
        httpServer.start(config.port());
        return httpServer.port();
    }

    public void stop() {
        httpServer.stop();
    }

    public RegisterClockEventUseCase registerClockEventUseCase() {
        return registerClockEventUseCase;
    }

    public QueryAttendanceUseCase queryAttendanceUseCase() {
        return queryAttendanceUseCase;
    }

    public ManageSchedulesUseCase manageSchedulesUseCase() {
        return manageSchedulesUseCase;
    }

    public ManageEmployeesUseCase manageEmployeesUseCase() {
        return manageEmployeesUseCase;
    }

    public ManageIncidentsUseCase manageIncidentsUseCase() {
        return manageIncidentsUseCase;
    }

    public ManageHolidaysUseCase manageHolidaysUseCase() {
        return manageHolidaysUseCase;
    }

    public QueryAuditLogUseCase queryAuditLogUseCase() {
        return queryAuditLogUseCase;
    }
}
