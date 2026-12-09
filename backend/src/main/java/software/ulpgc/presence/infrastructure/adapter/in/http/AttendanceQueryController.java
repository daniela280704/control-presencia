package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.QueryAttendanceUseCase;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class AttendanceQueryController {

    private final QueryAttendanceUseCase queryUseCase;

    public AttendanceQueryController(QueryAttendanceUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/attendance/current", this::getCurrentBoard);
        app.get("/api/attendance/daily", this::getDailySummary);
        app.get("/api/attendance/period", this::getPeriodReport);
        app.get("/api/reports/export", this::exportReport);
    }

    private void getCurrentBoard(Context ctx) {
        LocalDate date = HttpRequestParser.parseOptionalDate(ctx.queryParam("date"), "date");
        LocalDateTime now = HttpRequestParser.parseOptionalDateTime(ctx.queryParam("now"), "now");
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        LocalDateTime effectiveNow = now != null ? now : defaultEvalTimeFor(effectiveDate);
        ctx.json(queryUseCase.getCurrentPresenceBoard(effectiveDate, effectiveNow));
    }

    private void getDailySummary(Context ctx) {
        String employeeId = ctx.queryParam("employeeId");
        LocalDate date = HttpRequestParser.parseOptionalDate(ctx.queryParam("date"), "date");
        LocalDateTime now = HttpRequestParser.parseOptionalDateTime(ctx.queryParam("now"), "now");
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        LocalDateTime effectiveNow = now != null ? now : defaultEvalTimeFor(effectiveDate);
        ctx.json(queryUseCase.getDailySummary(employeeId, effectiveDate, effectiveNow));
    }

    private void getPeriodReport(Context ctx) {
        String employeeId = ctx.queryParam("employeeId");
        LocalDate from = HttpRequestParser.parseRequiredDate(ctx.queryParam("from"), "from");
        LocalDate to = HttpRequestParser.parseRequiredDate(ctx.queryParam("to"), "to");
        LocalDateTime now = HttpRequestParser.parseOptionalDateTime(ctx.queryParam("now"), "now");
        ctx.json(queryUseCase.getPeriodReport(employeeId, from, to, now));
    }

    private void exportReport(Context ctx) {
        String employeeId = ctx.queryParam("employeeId");
        LocalDate from = HttpRequestParser.parseRequiredDate(ctx.queryParam("from"), "from");
        LocalDate to = HttpRequestParser.parseRequiredDate(ctx.queryParam("to"), "to");
        LocalDateTime now = HttpRequestParser.parseOptionalDateTime(ctx.queryParam("now"), "now");
        String format = ctx.queryParam("format");

        if ("json".equalsIgnoreCase(format)) {
            ctx.header("Content-Disposition", "attachment; filename=\"informe-presencia-" + employeeId + ".json\"");
            ctx.json(queryUseCase.getPeriodReport(employeeId, from, to, now));
            return;
        }
        String csv = queryUseCase.exportPeriodReportCsv(employeeId, from, to, now);
        ctx.contentType("text/csv; charset=UTF-8");
        ctx.header("Content-Disposition", "attachment; filename=\"informe-presencia-" + employeeId + ".csv\"");
        ctx.result(csv);
    }

    private LocalDateTime defaultEvalTimeFor(LocalDate date) {
        LocalDate today = LocalDate.now();
        if (date.isBefore(today)) {
            return date.plusDays(1).atTime(12, 0);
        }
        return LocalDateTime.now();
    }
}
