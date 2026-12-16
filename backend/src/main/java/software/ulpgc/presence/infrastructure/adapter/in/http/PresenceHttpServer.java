package software.ulpgc.presence.infrastructure.adapter.in.http;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.json.JavalinJackson;
import software.ulpgc.presence.domain.exception.DomainException;
import software.ulpgc.presence.domain.exception.ErrorCode;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.ApiErrorResponse;

import java.time.Instant;
import java.util.Map;

public class PresenceHttpServer {

    private final Javalin app;

    public PresenceHttpServer(
            ClockController clockController,
            AttendanceQueryController attendanceQueryController,
            ScheduleController scheduleController,
            EmployeeController employeeController,
            IncidentController incidentController,
            HolidayController holidayController,
            AuditController auditController
    ) {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

        this.app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.bundledPlugins.enableCors(cors -> cors.addRule(it -> it.anyHost()));
            config.showJavalinBanner = false;
        });

        app.get("/api/health", ctx -> ctx.json(Map.of(
                "status", "UP",
                "service", "control-presencia-backend",
                "version", "2.8.4",
                "timestamp", Instant.now().toString()
        )));

        clockController.registerRoutes(app);
        attendanceQueryController.registerRoutes(app);
        scheduleController.registerRoutes(app);
        employeeController.registerRoutes(app);
        incidentController.registerRoutes(app);
        holidayController.registerRoutes(app);
        auditController.registerRoutes(app);

        registerExceptionHandlers();
    }

    private void registerExceptionHandlers() {
        app.exception(DomainException.class, (e, ctx) -> {
            int status = mapStatus(e.getErrorCode());
            ctx.status(status).json(new ApiErrorResponse(
                    Instant.now(),
                    status,
                    e.getErrorCode().name(),
                    e.getMessage(),
                    ctx.path()
            ));
        });

        app.exception(BadRequestResponse.class, (e, ctx) -> ctx.status(400).json(new ApiErrorResponse(
                Instant.now(),
                400,
                ErrorCode.INVALID_DATA.name(),
                "Faltan datos obligatorios o alguno de los valores no tiene un formato válido.",
                ctx.path()
        )));

        app.exception(Exception.class, (e, ctx) -> ctx.status(500).json(new ApiErrorResponse(
                Instant.now(),
                500,
                "INTERNAL_ERROR",
                "Ha ocurrido un error inesperado en el servidor. Inténtalo de nuevo.",
                ctx.path()
        )));
    }

    private int mapStatus(ErrorCode code) {
        return switch (code) {
            case EMPLOYEE_NOT_FOUND, SCHEDULE_NOT_FOUND, RESOURCE_NOT_FOUND -> 404;
            case DUPLICATE_CLOCK_EVENT, INCOHERENT_CLOCK_EVENT -> 409;
            case SCHEDULE_NOT_ASSIGNED, DATE_OUT_OF_PERIOD -> 422;
            case INVALID_DATA -> 400;
        };
    }

    public Javalin start(int port) {
        return app.start(port);
    }

    public void stop() {
        app.stop();
    }

    public int port() {
        return app.port();
    }
}
