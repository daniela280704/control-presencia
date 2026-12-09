package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.ManageSchedulesUseCase;
import software.ulpgc.presence.domain.exception.InvalidDataException;
import software.ulpgc.presence.domain.model.ScheduleType;
import software.ulpgc.presence.domain.model.ShiftExceptionType;
import software.ulpgc.presence.domain.model.TimeSlot;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.AssignScheduleRequest;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.SaveScheduleRequest;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.ShiftExceptionRequest;

import java.util.List;

public class ScheduleController {

    private final ManageSchedulesUseCase manageSchedulesUseCase;

    public ScheduleController(ManageSchedulesUseCase manageSchedulesUseCase) {
        this.manageSchedulesUseCase = manageSchedulesUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/schedules", ctx -> ctx.json(manageSchedulesUseCase.listSchedules()));
        app.get("/api/schedules/{id}", ctx -> ctx.json(manageSchedulesUseCase.getSchedule(ctx.pathParam("id"))));
        app.post("/api/schedules", this::createSchedule);
        app.put("/api/schedules/{id}", this::updateSchedule);
        app.delete("/api/schedules/{id}", this::deleteSchedule);

        app.get("/api/assignments", ctx -> ctx.json(manageSchedulesUseCase.listAssignments(ctx.queryParam("employeeId"))));
        app.post("/api/assignments", this::assignSchedule);

        app.get("/api/shift-exceptions", ctx -> ctx.json(manageSchedulesUseCase.listShiftExceptions(ctx.queryParam("employeeId"))));
        app.post("/api/shift-exceptions", this::registerShiftException);
        app.delete("/api/shift-exceptions/{id}", this::deleteShiftException);
    }

    private void createSchedule(Context ctx) {
        SaveScheduleRequest body = ctx.bodyAsClass(SaveScheduleRequest.class);
        var saved = manageSchedulesUseCase.createSchedule(toCommand(body));
        ctx.status(201).json(saved);
    }

    private void updateSchedule(Context ctx) {
        String id = ctx.pathParam("id");
        SaveScheduleRequest body = ctx.bodyAsClass(SaveScheduleRequest.class);
        var saved = manageSchedulesUseCase.updateSchedule(id, toCommand(body));
        ctx.json(saved);
    }

    private void deleteSchedule(Context ctx) {
        String actor = ctx.queryParam("actor");
        manageSchedulesUseCase.deleteSchedule(ctx.pathParam("id"), actor != null ? actor : "admin");
        ctx.status(204);
    }

    private void assignSchedule(Context ctx) {
        AssignScheduleRequest body = ctx.bodyAsClass(AssignScheduleRequest.class);
        var saved = manageSchedulesUseCase.assignSchedule(new ManageSchedulesUseCase.AssignScheduleCommand(
                body.employeeId(),
                body.scheduleId(),
                HttpRequestParser.parseRequiredDate(body.startDate(), "startDate"),
                HttpRequestParser.parseRequiredDate(body.endDate(), "endDate"),
                body.notes(),
                body.actor() != null ? body.actor() : "admin"
        ));
        ctx.status(201).json(saved);
    }

    private void registerShiftException(Context ctx) {
        ShiftExceptionRequest body = ctx.bodyAsClass(ShiftExceptionRequest.class);
        ShiftExceptionType type = HttpRequestParser.parseEnum(body.type(), ShiftExceptionType.class, "type", true);
        TimeSlot slot = body.customSlot() != null ? HttpRequestParser.parseTimeSlot(body.customSlot()) : null;
        var saved = manageSchedulesUseCase.registerShiftException(new ManageSchedulesUseCase.RegisterShiftExceptionCommand(
                body.employeeId(),
                HttpRequestParser.parseRequiredDate(body.date(), "date"),
                type,
                slot,
                body.reason(),
                body.actor() != null ? body.actor() : "admin"
        ));
        ctx.status(201).json(saved);
    }

    private void deleteShiftException(Context ctx) {
        String actor = ctx.queryParam("actor");
        manageSchedulesUseCase.deleteShiftException(ctx.pathParam("id"), actor != null ? actor : "admin");
        ctx.status(204);
    }

    private ManageSchedulesUseCase.SaveScheduleCommand toCommand(SaveScheduleRequest body) {
        if (body == null) {
            throw new InvalidDataException("El cuerpo JSON del horario es obligatorio.");
        }
        ScheduleType type = HttpRequestParser.parseEnum(body.type(), ScheduleType.class, "type", true);
        if (body.slots() == null || body.slots().isEmpty()) {
            throw new InvalidDataException("Debe definir al menos un tramo horario en 'slots'.");
        }
        List<TimeSlot> slots = body.slots().stream().map(HttpRequestParser::parseTimeSlot).toList();
        return new ManageSchedulesUseCase.SaveScheduleCommand(
                body.code(),
                body.name(),
                body.description(),
                type,
                body.workCenter(),
                HttpRequestParser.parseDays(body.workingDays()),
                slots,
                body.graceMinutes() != null ? body.graceMinutes() : 10,
                body.actor() != null ? body.actor() : "admin"
        );
    }
}
