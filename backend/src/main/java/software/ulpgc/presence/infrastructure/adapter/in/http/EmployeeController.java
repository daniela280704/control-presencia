package software.ulpgc.presence.infrastructure.adapter.in.http;

import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.port.in.ManageEmployeesUseCase;
import software.ulpgc.presence.infrastructure.adapter.in.http.dto.CreateEmployeeRequest;

public class EmployeeController {

    private final ManageEmployeesUseCase manageEmployeesUseCase;

    public EmployeeController(ManageEmployeesUseCase manageEmployeesUseCase) {
        this.manageEmployeesUseCase = manageEmployeesUseCase;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/employees", ctx -> ctx.json(manageEmployeesUseCase.listEmployees()));
        app.get("/api/employees/{id}", ctx -> ctx.json(manageEmployeesUseCase.getEmployee(ctx.pathParam("id"))));
        app.post("/api/employees", this::createEmployee);
    }

    private void createEmployee(Context ctx) {
        CreateEmployeeRequest body = ctx.bodyAsClass(CreateEmployeeRequest.class);
        var saved = manageEmployeesUseCase.createEmployee(new ManageEmployeesUseCase.CreateEmployeeCommand(
                body.code(),
                body.fullName(),
                body.department(),
                body.workCenter(),
                body.role(),
                body.actor() != null ? body.actor() : "admin"
        ));
        ctx.status(201).json(saved);
    }
}
