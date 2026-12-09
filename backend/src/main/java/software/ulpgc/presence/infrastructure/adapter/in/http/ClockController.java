package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.QueryAttendanceUseCase;
import software.ulpgc.presence.application.port.in.RegisterClockEventUseCase;
import software.ulpgc.presence.domain.model.ClockEventType;
import software.ulpgc.presence.domain.model.ClockOrigin;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.ClockEventRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class ClockController {

    private final RegisterClockEventUseCase registerUseCase;
    private final QueryAttendanceUseCase queryUseCase;

    public ClockController(RegisterClockEventUseCase registerUseCase, QueryAttendanceUseCase queryUseCase) {
        this.registerUseCase = registerUseCase;
        this.queryUseCase = queryUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.post("/api/clock-events", this::registerClockEvent);
        app.get("/api/clock-events", this::listClockEvents);
    }

    private void registerClockEvent(Context ctx) {
        ClockEventRequest body = ctx.bodyAsClass(ClockEventRequest.class);
        ClockEventType type = HttpRequestParser.parseEnum(body.type(), ClockEventType.class, "type", true);
        ClockOrigin origin = HttpRequestParser.parseEnum(body.origin(), ClockOrigin.class, "origin", false);
        LocalDateTime timestamp = HttpRequestParser.parseOptionalDateTime(body.timestamp(), "timestamp");

        var result = registerUseCase.register(new RegisterClockEventUseCase.RegisterClockCommand(
                body.employeeId(),
                type,
                timestamp,
                origin != null ? origin : ClockOrigin.WEB,
                body.notes()
        ));
        ctx.status(201).json(result);
    }

    private void listClockEvents(Context ctx) {
        String employeeId = ctx.queryParam("employeeId");
        if (employeeId == null || employeeId.isBlank()) {
            int limit = ctx.queryParamAsClass("limit", Integer.class).getOrDefault(50);
            ctx.json(queryUseCase.getRecentClockEvents(limit));
            return;
        }
        LocalDate from = HttpRequestParser.parseOptionalDate(ctx.queryParam("from"), "from");
        LocalDate to = HttpRequestParser.parseOptionalDate(ctx.queryParam("to"), "to");
        LocalDate effectiveFrom = from != null ? from : LocalDate.now().minusDays(7);
        LocalDate effectiveTo = to != null ? to : LocalDate.now();
        ctx.json(queryUseCase.getClockEvents(employeeId, effectiveFrom, effectiveTo));
    }
}
