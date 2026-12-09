package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.ManageIncidentsUseCase;
import software.ulpgc.presence.domain.model.IncidentStatus;
import software.ulpgc.presence.domain.model.IncidentType;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.JustifyIncidentRequest;

import java.time.LocalDate;

public class IncidentController {

    private final ManageIncidentsUseCase manageIncidentsUseCase;

    public IncidentController(ManageIncidentsUseCase manageIncidentsUseCase) {
        this.manageIncidentsUseCase = manageIncidentsUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/incidents", this::listIncidents);
        app.patch("/api/incidents/{id}/justify", this::justifyIncident);
        app.patch("/api/incidents/{id}/resolve", this::resolveIncident);
    }

    private void listIncidents(Context ctx) {
        String employeeId = ctx.queryParam("employeeId");
        LocalDate from = HttpRequestParser.parseOptionalDate(ctx.queryParam("from"), "from");
        LocalDate to = HttpRequestParser.parseOptionalDate(ctx.queryParam("to"), "to");
        IncidentType type = HttpRequestParser.parseEnum(ctx.queryParam("type"), IncidentType.class, "type", false);
        IncidentStatus status = HttpRequestParser.parseEnum(ctx.queryParam("status"), IncidentStatus.class, "status", false);

        ctx.json(manageIncidentsUseCase.listIncidents(employeeId, from, to, type, status));
    }

    private void justifyIncident(Context ctx) {
        JustifyIncidentRequest body = ctx.bodyAsClass(JustifyIncidentRequest.class);
        var updated = manageIncidentsUseCase.justifyIncident(
                ctx.pathParam("id"),
                body.justification(),
                body.actor()
        );
        ctx.json(updated);
    }

    private void resolveIncident(Context ctx) {
        JustifyIncidentRequest body = ctx.bodyAsClass(JustifyIncidentRequest.class);
        var updated = manageIncidentsUseCase.resolveIncident(
                ctx.pathParam("id"),
                body.note(),
                body.actor()
        );
        ctx.json(updated);
    }
}
