package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.ManageHolidaysUseCase;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.CreateHolidayRequest;

public class HolidayController {

    private final ManageHolidaysUseCase manageHolidaysUseCase;

    public HolidayController(ManageHolidaysUseCase manageHolidaysUseCase) {
        this.manageHolidaysUseCase = manageHolidaysUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/holidays", ctx -> ctx.json(manageHolidaysUseCase.listHolidays()));
        app.post("/api/holidays", this::createHoliday);
        app.delete("/api/holidays/{id}", this::deleteHoliday);
    }

    private void createHoliday(Context ctx) {
        CreateHolidayRequest body = ctx.bodyAsClass(CreateHolidayRequest.class);
        var saved = manageHolidaysUseCase.createHoliday(
                HttpRequestParser.parseRequiredDate(body.date(), "date"),
                body.name(),
                body.workCenter(),
                body.actor() != null ? body.actor() : "admin"
        );
        ctx.status(201).json(saved);
    }

    private void deleteHoliday(Context ctx) {
        String actor = ctx.queryParam("actor");
        manageHolidaysUseCase.deleteHoliday(ctx.pathParam("id"), actor != null ? actor : "admin");
        ctx.status(204);
    }
}
