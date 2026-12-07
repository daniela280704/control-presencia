package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import software.ulpgc.presence.application.port.in.QueryAuditLogUseCase;

public class AuditController {

    private final QueryAuditLogUseCase queryAuditLogUseCase;

    public AuditController(QueryAuditLogUseCase queryAuditLogUseCase) {
        this.queryAuditLogUseCase = queryAuditLogUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/audit-logs", ctx -> {
            int limit = ctx.queryParamAsClass("limit", Integer.class).getOrDefault(60);
            ctx.json(queryAuditLogUseCase.getRecentEntries(limit));
        });
    }
}
