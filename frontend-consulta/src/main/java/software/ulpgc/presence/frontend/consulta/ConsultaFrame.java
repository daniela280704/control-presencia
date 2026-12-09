package software.ulpgc.presence.frontend.consulta;

import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.frontend.common.command.CommandBus;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class ConsultaFrame extends JFrame {

    private final PresenceGateway gateway;
    private final CommandBus commandBus;

    private final AppHeaderPanel headerPanel;
    private final FeedbackBanner feedbackBanner = new FeedbackBanner();
    private final JTabbedPane tabs = new JTabbedPane();

    // Estado compartido
    private Map<String, Employee> employeeMap = new HashMap<>();
    private List<DailyAttendanceSummary> currentBoard = List.of();
    private List<DailyAttendanceSummary> filteredBoard = List.of();
    private List<Incident> currentIncidents = List.of();

    // Tab 1: Tablero diario
    private final JTextField boardDateField = new JTextField(LocalDate.now().toString(), 11);
    private final JComboBox<String> boardCenterCombo = new JComboBox<>(
            new String[]{"ALL", "OFICINA_CENTRAL", "RESTAURANTE_ATLANTICO", "HOSPITAL_INSULAR"});
    private final JLabel kpiBoardTotal = new JLabel("0");
    private final JLabel kpiBoardPresent = new JLabel("0");
    private final JLabel kpiBoardIncidents = new JLabel("0");
    private final JLabel kpiBoardAbsent = new JLabel("0");
    private final DefaultTableModel boardModel = readOnlyModel(
            "Empleado", "Centro", "Horario / Tipo", "Estado", "Tramos esperados", "Trabajado / Esperado", "Desviación", "Incidencias");
    private final JTable boardTable = new JTable(boardModel);

    // Tab 2: Periodo
    private final JComboBox<EmployeeItem> periodEmployeeCombo = new JComboBox<>();
    private final JTextField periodFromField = new JTextField(LocalDate.now().minusDays(5).toString(), 11);
    private final JTextField periodToField = new JTextField(LocalDate.now().toString(), 11);
    private final JLabel kpiPeriodWorked = new JLabel("0h 00m");
    private final JLabel kpiPeriodDeviation = new JLabel("0h 00m");
    private final JLabel kpiPeriodDays = new JLabel("0");
    private final JLabel kpiPeriodGuards = new JLabel("0 / 0");
    private final DefaultTableModel periodModel = readOnlyModel(
            "Fecha", "Estado", "Regla de dominio", "Fichajes", "Esperado", "Trabajado", "Desviación", "Detalles / Alertas");
    private final JTable periodTable = new JTable(periodModel);

    // Tab 3: Incidencias
    private final JComboBox<EmployeeFilterItem> incEmployeeCombo = new JComboBox<>();
    private final JTextField incFromField = new JTextField("", 10);
    private final JTextField incToField = new JTextField("", 10);
    private final JComboBox<String> incTypeCombo = new JComboBox<>(
            new String[]{"ALL", "LATE_ARRIVAL", "EARLY_DEPARTURE", "MISSING_CLOCK_OUT", "ABSENCE", "OVERTIME", "UNSCHEDULED_CLOCK"});
    private final JComboBox<String> incStatusCombo = new JComboBox<>(
            new String[]{"ALL", "OPEN", "JUSTIFIED", "RESOLVED"});
    private final DefaultTableModel incidentsModel = readOnlyModel(
            "ID", "Fecha", "Empleado", "Tipo", "Estado", "Descripción", "Desviación", "Justificación / Responsable");
    private final JTable incidentsTable = new JTable(incidentsModel);

    // Tab 4: Auditoría
    private final DefaultTableModel auditModel = readOnlyModel(
            "Marca temporal", "Actor", "Acción", "Entidad", "ID", "Detalle");
    private final JTable auditTable = new JTable(auditModel);

    public ConsultaFrame(PresenceGateway gateway) {
        super("App 2 · Consulta de Presencia e Incidencias — Control de Presencia");
        this.gateway = gateway;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        this.headerPanel = new AppHeaderPanel(
                "CI",
                "Consulta de Presencia e Incidencias",
                "App 2 (Swing) · Tablero diario, periodos, justificaciones y auditoría",
                gateway.baseUrl(),
                UiTheme.ACCENT_CONSULTA,
                this::refreshAllAsync
        );

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1340, 820);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);

        buildLayout();
        refreshAllAsync();
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG);
        root.add(headerPanel, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(14, 20, 18, 20));
        content.add(feedbackBanner, BorderLayout.NORTH);

        tabs.setFont(UiTheme.FONT_BOLD);
        tabs.addTab("Tablero de Presencia", buildBoardTab());
        tabs.addTab("Resumen por Persona y Periodo", buildPeriodTab());
        tabs.addTab("Incidencias y Justificaciones", buildIncidentsTab());
        tabs.addTab("Trazabilidad y Auditoría", buildAuditTab());

        tabs.addChangeListener(e -> {
            int idx = tabs.getSelectedIndex();
            if (idx == 2) loadIncidentsAsync();
            if (idx == 3) loadAuditAsync();
        });

        content.add(tabs, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildBoardTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        // Barra superior de filtros
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(10));
        controls.add(UiTheme.fieldLabel("Fecha:"));
        boardDateField.setFont(UiTheme.FONT_MONO);
        controls.add(boardDateField);
        controls.add(UiTheme.fieldLabel("Centro:"));
        boardCenterCombo.addActionListener(e -> renderBoardTable());
        controls.add(boardCenterCombo);

        JButton btnQuery = UiTheme.primaryButton("Consultar fecha", UiTheme.ACCENT_CONSULTA);
        btnQuery.addActionListener(e -> loadBoardAsync());
        controls.add(btnQuery);

        JButton btnInspect = UiTheme.outlineButton("Ver periodo del seleccionado");
        btnInspect.addActionListener(e -> openSelectedEmployeePeriod());
        controls.add(btnInspect);

        // KPIs
        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 0));
        kpis.setOpaque(false);
        kpis.add(UiTheme.createKpiCard("Personas evaluadas", kpiBoardTotal, "Equipo consultado", UiTheme.TEXT));
        kpis.add(UiTheme.createKpiCard("Presentes / Completados", kpiBoardPresent, "Incluye guardias activas", UiTheme.SUCCESS));
        kpis.add(UiTheme.createKpiCard("Retrasos / Incidencias", kpiBoardIncidents, "Requieren seguimiento", UiTheme.WARNING));
        kpis.add(UiTheme.createKpiCard("Ausentes", kpiBoardAbsent, "Sin fichaje en jornada", UiTheme.DANGER));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(controls, BorderLayout.NORTH);
        top.add(kpis, BorderLayout.CENTER);

        // Tabla
        UiTheme.styleTable(boardTable);
        boardTable.getColumnModel().getColumn(3).setCellRenderer(new BadgeTableCellRenderer());
        boardTable.getColumnModel().getColumn(0).setPreferredWidth(180);
        boardTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        boardTable.getColumnModel().getColumn(2).setPreferredWidth(210);
        boardTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        boardTable.getColumnModel().getColumn(4).setPreferredWidth(210);
        boardTable.getColumnModel().getColumn(5).setPreferredWidth(120);
        boardTable.getColumnModel().getColumn(6).setPreferredWidth(90);
        boardTable.getColumnModel().getColumn(7).setPreferredWidth(110);
        boardTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openSelectedEmployeePeriod();
                }
            }
        });

        JPanel tableCard = UiTheme.createCard("Estado de presencia del equipo", "Doble clic sobre una fila para abrir su informe de periodo");
        tableCard.add(new JScrollPane(boardTable), BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPeriodTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(10));
        controls.add(UiTheme.fieldLabel("Empleado:"));
        periodEmployeeCombo.setPreferredSize(new Dimension(280, 32));
        controls.add(periodEmployeeCombo);
        controls.add(UiTheme.fieldLabel("Desde:"));
        periodFromField.setFont(UiTheme.FONT_MONO);
        controls.add(periodFromField);
        controls.add(UiTheme.fieldLabel("Hasta:"));
        periodToField.setFont(UiTheme.FONT_MONO);
        controls.add(periodToField);

        JButton btnLoad = UiTheme.primaryButton("Generar resumen", UiTheme.ACCENT_CONSULTA);
        btnLoad.addActionListener(e -> loadPeriodAsync());
        controls.add(btnLoad);

        JButton btnCsv = UiTheme.outlineButton("Exportar CSV");
        btnCsv.addActionListener(e -> exportPeriodReport("csv"));
        controls.add(btnCsv);

        JButton btnJson = UiTheme.outlineButton("Exportar JSON");
        btnJson.addActionListener(e -> exportPeriodReport("json"));
        controls.add(btnJson);

        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 0));
        kpis.setOpaque(false);
        kpis.add(UiTheme.createKpiCard("Horas trabajadas", kpiPeriodWorked, "Total computable del periodo", UiTheme.TEXT));
        kpis.add(UiTheme.createKpiCard("Desviación acumulada", kpiPeriodDeviation, "Trabajado vs esperado", UiTheme.ACCENT_CONSULTA));
        kpis.add(UiTheme.createKpiCard("Días con presencia", kpiPeriodDays, "Jornadas con asistencia", UiTheme.SUCCESS));
        kpis.add(UiTheme.createKpiCard("Guardias / Festivos", kpiPeriodGuards, "Guardias 24h / Festivos trabajados", UiTheme.PURPLE));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(controls, BorderLayout.NORTH);
        top.add(kpis, BorderLayout.CENTER);

        UiTheme.styleTable(periodTable);
        periodTable.getColumnModel().getColumn(1).setCellRenderer(new BadgeTableCellRenderer());
        JPanel tableCard = UiTheme.createCard("Desglose diario del periodo", "Cálculo de horas, desviaciones, salientes de guardia y cobertura en festivos");
        tableCard.add(new JScrollPane(periodTable), BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildIncidentsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(10));
        controls.add(UiTheme.fieldLabel("Empleado:"));
        incEmployeeCombo.setPreferredSize(new Dimension(210, 30));
        controls.add(incEmployeeCombo);
        controls.add(UiTheme.fieldLabel("Desde:"));
        incFromField.setFont(UiTheme.FONT_MONO);
        incFromField.putClientProperty("JTextField.placeholderText", "yyyy-MM-dd");
        controls.add(incFromField);
        controls.add(UiTheme.fieldLabel("Hasta:"));
        incToField.setFont(UiTheme.FONT_MONO);
        incToField.putClientProperty("JTextField.placeholderText", "yyyy-MM-dd");
        controls.add(incToField);
        controls.add(UiTheme.fieldLabel("Tipo:"));
        controls.add(incTypeCombo);
        controls.add(UiTheme.fieldLabel("Estado:"));
        controls.add(incStatusCombo);

        JButton btnFilter = UiTheme.primaryButton("Aplicar filtros", UiTheme.ACCENT_CONSULTA);
        btnFilter.addActionListener(e -> loadIncidentsAsync());
        controls.add(btnFilter);

        // Barra de acciones (Justificar / Resolver)
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        JButton btnJustify = UiTheme.primaryButton("Justificar incidencia seleccionada", UiTheme.ACCENT_CONSULTA);
        btnJustify.addActionListener(e -> handleIncidentAction(false));
        JButton btnResolve = UiTheme.outlineButton("Marcar como resuelta (PATCH /resolve)");
        btnResolve.addActionListener(e -> handleIncidentAction(true));
        actions.add(btnJustify);
        actions.add(btnResolve);

        UiTheme.styleTable(incidentsTable);
        incidentsTable.getColumnModel().getColumn(4).setCellRenderer(new BadgeTableCellRenderer());
        incidentsTable.getColumnModel().getColumn(0).setPreferredWidth(105);
        incidentsTable.getColumnModel().getColumn(1).setPreferredWidth(90);
        incidentsTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        incidentsTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        incidentsTable.getColumnModel().getColumn(4).setPreferredWidth(95);
        incidentsTable.getColumnModel().getColumn(5).setPreferredWidth(270);
        incidentsTable.getColumnModel().getColumn(6).setPreferredWidth(80);
        incidentsTable.getColumnModel().getColumn(7).setPreferredWidth(200);

        JPanel tableCard = UiTheme.createCard(
                "Gestión de incidencias y justificaciones auditables",
                "Idea propia: justifica o resuelve incidencias con trazabilidad sin alterar los fichajes originales"
        );
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(new JScrollPane(incidentsTable), BorderLayout.CENTER);
        tableCard.add(inner, BorderLayout.CENTER);

        panel.add(controls, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildAuditTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        UiTheme.styleTable(auditTable);
        auditTable.getColumnModel().getColumn(0).setPreferredWidth(145);
        auditTable.getColumnModel().getColumn(1).setPreferredWidth(125);
        auditTable.getColumnModel().getColumn(2).setPreferredWidth(160);
        auditTable.getColumnModel().getColumn(3).setPreferredWidth(130);
        auditTable.getColumnModel().getColumn(4).setPreferredWidth(115);
        auditTable.getColumnModel().getColumn(5).setPreferredWidth(390);

        JPanel card = UiTheme.createCard(
                "Registro de auditoría y trazabilidad",
                "Historial persistente de fichajes, cambios de horario, asignaciones, festivos y justificaciones"
        );
        card.add(new JScrollPane(auditTable), BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    public void selectTab(int index) {
        tabs.setSelectedIndex(index);
    }

    public void refreshAllAsync() {
        commandBus.executeAsync(() -> {
            HealthStatus health = gateway.checkHealth();
            List<Employee> employees = gateway.listEmployees();
            LocalDate boardDate = parseDateOrDefault(boardDateField.getText(), LocalDate.now());
            List<DailyAttendanceSummary> board = gateway.getCurrentPresenceBoard(boardDate);
            List<Incident> incidents = gateway.listIncidents(null, null, null, null, null);
            List<AuditEntry> audits = gateway.listAuditLogs(80);
            PeriodAttendanceReport report = employees.isEmpty() ? null : gateway.getPeriodReport(
                    employees.get(0).id(),
                    parseDateOrDefault(periodFromField.getText(), LocalDate.now().minusDays(5)),
                    parseDateOrDefault(periodToField.getText(), LocalDate.now())
            );
            return new FullSnapshot(health, employees, board, report, incidents, audits);
        }, snapshot -> {
            headerPanel.setHealthOnline(snapshot.health());
            applyEmployees(snapshot.employees());
            currentBoard = snapshot.board();
            renderBoardTable();
            if (snapshot.report() != null) {
                renderPeriodReport(snapshot.report());
            }
            renderIncidents(snapshot.incidents());
            renderAudit(snapshot.audits());
        });
    }

    public void loadInitialDataSync() {
        HealthStatus health = gateway.checkHealth();
        List<Employee> employees = gateway.listEmployees();
        List<DailyAttendanceSummary> board = gateway.getCurrentPresenceBoard(LocalDate.now());
        List<Incident> incidents = gateway.listIncidents(null, null, null, null, null);
        List<AuditEntry> audits = gateway.listAuditLogs(80);
        PeriodAttendanceReport report = employees.isEmpty() ? null : gateway.getPeriodReport(
                employees.get(0).id(), LocalDate.now().minusDays(5), LocalDate.now());

        headerPanel.setHealthOnline(health);
        applyEmployees(employees);
        currentBoard = board;
        renderBoardTable();
        if (report != null) {
            renderPeriodReport(report);
        }
        renderIncidents(incidents);
        renderAudit(audits);
    }

    private void applyEmployees(List<Employee> employees) {
        employeeMap = new HashMap<>();
        DefaultComboBoxModel<EmployeeItem> periodModelCombo = new DefaultComboBoxModel<>();
        DefaultComboBoxModel<EmployeeFilterItem> incFilterModel = new DefaultComboBoxModel<>();
        incFilterModel.addElement(new EmployeeFilterItem(null, "Todos los empleados"));
        for (Employee emp : employees) {
            employeeMap.put(emp.id(), emp);
            periodModelCombo.addElement(new EmployeeItem(emp));
            incFilterModel.addElement(new EmployeeFilterItem(emp.id(), emp.code() + " · " + emp.fullName()));
        }
        periodEmployeeCombo.setModel(periodModelCombo);
        incEmployeeCombo.setModel(incFilterModel);
    }

    private void loadBoardAsync() {
        LocalDate date = parseDateOrThrow(boardDateField.getText(), "Fecha del tablero");
        commandBus.executeAsync(
                () -> gateway.getCurrentPresenceBoard(date),
                board -> {
                    currentBoard = board;
                    renderBoardTable();
                }
        );
    }

    private void renderBoardTable() {
        String center = (String) boardCenterCombo.getSelectedItem();
        filteredBoard = currentBoard.stream()
                .filter(r -> center == null || "ALL".equals(center) || center.equals(r.workCenter()))
                .toList();

        long present = filteredBoard.stream()
                .filter(r -> r.status() == PresenceStatus.PRESENT || r.status() == PresenceStatus.COMPLETED || r.status() == PresenceStatus.ON_GUARD)
                .count();
        long incCount = filteredBoard.stream()
                .filter(r -> r.status() == PresenceStatus.LATE || r.status() == PresenceStatus.EARLY_DEPARTURE
                        || r.status() == PresenceStatus.PENDING_CLOCK_OUT || r.status() == PresenceStatus.INCIDENT)
                .count();
        long absent = filteredBoard.stream().filter(r -> r.status() == PresenceStatus.ABSENT).count();

        kpiBoardTotal.setText(String.valueOf(filteredBoard.size()));
        kpiBoardPresent.setText(String.valueOf(present));
        kpiBoardIncidents.setText(String.valueOf(incCount));
        kpiBoardAbsent.setText(String.valueOf(absent));

        boardModel.setRowCount(0);
        for (DailyAttendanceSummary r : filteredBoard) {
            long openInc = r.incidents() == null ? 0 : r.incidents().stream().filter(i -> i.status() == IncidentStatus.OPEN).count();
            long justInc = r.incidents() == null ? 0 : r.incidents().stream().filter(i -> i.status() == IncidentStatus.JUSTIFIED).count();
            String incLabel = openInc > 0 ? openInc + " abierta(s)" : (justInc > 0 ? justInc + " justificada(s)" : "Ninguna");

            boardModel.addRow(new Object[]{
                    r.employeeCode() + " · " + r.employeeName(),
                    r.workCenter(),
                    (r.scheduleName() != null ? r.scheduleName() : "Sin horario") + " (" + UiFormatters.scheduleTypeLabel(r.scheduleType()) + ")",
                    UiFormatters.presenceStatusLabel(r.status()),
                    UiFormatters.formatSlots(r.expectedSlots()),
                    UiFormatters.formatMinutes(r.workedMinutes()) + " / " + UiFormatters.formatMinutes(r.expectedMinutes()),
                    UiFormatters.formatDeviation(r.deviationMinutes()),
                    incLabel
            });
        }
    }

    private void openSelectedEmployeePeriod() {
        int viewRow = boardTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona una fila de empleado en el tablero para inspeccionar su periodo.");
            return;
        }
        int modelRow = boardTable.convertRowIndexToModel(viewRow);
        if (modelRow >= 0 && modelRow < filteredBoard.size()) {
            String empId = filteredBoard.get(modelRow).employeeId();
            for (int i = 0; i < periodEmployeeCombo.getItemCount(); i++) {
                if (periodEmployeeCombo.getItemAt(i).employee().id().equals(empId)) {
                    periodEmployeeCombo.setSelectedIndex(i);
                    break;
                }
            }
            tabs.setSelectedIndex(1);
            loadPeriodAsync();
        }
    }

    private void loadPeriodAsync() {
        Object sel = periodEmployeeCombo.getSelectedItem();
        if (!(sel instanceof EmployeeItem item)) return;
        try {
            LocalDate from = parseDateOrThrow(periodFromField.getText(), "Desde");
            LocalDate to = parseDateOrThrow(periodToField.getText(), "Hasta");
            commandBus.executeAsync(
                    () -> gateway.getPeriodReport(item.employee().id(), from, to),
                    this::renderPeriodReport
            );
        } catch (IllegalArgumentException ex) {
            feedbackBanner.showError(ex);
        }
    }

    private void renderPeriodReport(PeriodAttendanceReport report) {
        kpiPeriodWorked.setText(UiFormatters.formatMinutes(report.totalWorkedMinutes()));
        kpiPeriodDeviation.setText(UiFormatters.formatDeviation(report.totalDeviationMinutes()));
        kpiPeriodDays.setText(String.valueOf(report.daysPresent()));
        kpiPeriodGuards.setText(report.guardDays() + " / " + report.holidayDaysWorked());

        periodModel.setRowCount(0);
        for (DailyAttendanceSummary d : report.dailySummaries()) {
            String clocks = d.clockEvents() == null || d.clockEvents().isEmpty()
                    ? "Sin fichajes"
                    : d.clockEvents().stream()
                    .map(c -> c.type() + " " + UiFormatters.formatTime(c.timestamp()))
                    .collect(Collectors.joining("  "));

            StringBuilder details = new StringBuilder();
            if (d.postGuardRestRecommended()) details.append("[Saliente guardia 24h] ");
            if (d.holidayWorked()) details.append("[Festivo trabajado] ");
            if (d.incidents() != null && !d.incidents().isEmpty()) {
                details.append(d.incidents().stream()
                        .map(i -> UiFormatters.incidentTypeLabel(i.type()) + " (" + UiFormatters.incidentStatusLabel(i.status()) + ")")
                        .collect(Collectors.joining("; ")));
            } else if (details.isEmpty() && d.notes() != null) {
                details.append(d.notes());
            }

            periodModel.addRow(new Object[]{
                    d.date().toString(),
                    UiFormatters.presenceStatusLabel(d.status()),
                    d.ruleApplied(),
                    clocks,
                    UiFormatters.formatMinutes(d.expectedMinutes()),
                    UiFormatters.formatMinutes(d.workedMinutes()),
                    UiFormatters.formatDeviation(d.deviationMinutes()),
                    details.toString()
            });
        }
    }

    private void exportPeriodReport(String format) {
        Object sel = periodEmployeeCombo.getSelectedItem();
        if (!(sel instanceof EmployeeItem item)) return;
        try {
            LocalDate from = parseDateOrThrow(periodFromField.getText(), "Desde");
            LocalDate to = parseDateOrThrow(periodToField.getText(), "Hasta");
            commandBus.executeAsync(
                    () -> gateway.exportReport(item.employee().id(), from, to, format),
                    content -> {
                        JFileChooser chooser = new JFileChooser();
                        chooser.setSelectedFile(new java.io.File("informe-" + item.employee().code() + "-" + from + "." + format));
                        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                            try {
                                Files.writeString(chooser.getSelectedFile().toPath(), content, StandardCharsets.UTF_8);
                                feedbackBanner.showSuccess("Informe exportado (" + format.toUpperCase() + ")",
                                        "Guardado en " + chooser.getSelectedFile().getName());
                            } catch (IOException io) {
                                feedbackBanner.showError(io);
                            }
                        }
                    }
            );
        } catch (IllegalArgumentException ex) {
            feedbackBanner.showError(ex);
        }
    }

    private void loadIncidentsAsync() {
        try {
            EmployeeFilterItem empSel = (EmployeeFilterItem) incEmployeeCombo.getSelectedItem();
            String empId = empSel != null ? empSel.employeeId() : null;
            LocalDate from = parseOptionalDate(incFromField.getText(), "Desde");
            LocalDate to = parseOptionalDate(incToField.getText(), "Hasta");
            String typeRaw = (String) incTypeCombo.getSelectedItem();
            String statusRaw = (String) incStatusCombo.getSelectedItem();
            IncidentType type = typeRaw != null && !"ALL".equals(typeRaw) ? IncidentType.valueOf(typeRaw) : null;
            IncidentStatus status = statusRaw != null && !"ALL".equals(statusRaw) ? IncidentStatus.valueOf(statusRaw) : null;

            commandBus.executeAsync(
                    () -> gateway.listIncidents(empId, from, to, type, status),
                    this::renderIncidents
            );
        } catch (IllegalArgumentException ex) {
            feedbackBanner.showError(ex);
        }
    }

    private void renderIncidents(List<Incident> incidents) {
        currentIncidents = incidents;
        incidentsModel.setRowCount(0);
        for (Incident inc : incidents) {
            Employee emp = employeeMap.get(inc.employeeId());
            String empLabel = emp != null ? emp.code() + " · " + emp.fullName() : inc.employeeId();
            String justInfo = inc.justification() != null && !inc.justification().isBlank()
                    ? inc.justification() + (inc.justifiedBy() != null && !inc.justifiedBy().isBlank() ? " (" + inc.justifiedBy() + ")" : "")
                    : "Sin justificar";
            incidentsModel.addRow(new Object[]{
                    inc.id(),
                    inc.date().toString(),
                    empLabel,
                    UiFormatters.incidentTypeLabel(inc.type()),
                    UiFormatters.incidentStatusLabel(inc.status()),
                    inc.description(),
                    UiFormatters.formatDeviation(inc.deviationMinutes()),
                    justInfo
            });
        }
    }

    private void handleIncidentAction(boolean resolveMode) {
        int viewRow = incidentsTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona una incidencia en la tabla para " + (resolveMode ? "resolverla." : "justificarla."));
            return;
        }
        int modelRow = incidentsTable.convertRowIndexToModel(viewRow);
        Incident inc = currentIncidents.get(modelRow);

        JTextField actorField = new JTextField("Coordinación RRHH", 24);
        JTextArea reasonArea = new JTextArea(3, 24);
        reasonArea.setLineWrap(true);
        reasonArea.setWrapStyleWord(true);

        JPanel form = new JPanel(new BorderLayout(0, 8));
        JPanel actorRow = new JPanel(new BorderLayout(0, 4));
        actorRow.add(new JLabel("Responsable / Supervisor:"), BorderLayout.NORTH);
        actorRow.add(actorField, BorderLayout.CENTER);
        JPanel noteRow = new JPanel(new BorderLayout(0, 4));
        noteRow.add(new JLabel(resolveMode ? "Nota de resolución (opcional):" : "Motivo de la justificación:"), BorderLayout.NORTH);
        noteRow.add(new JScrollPane(reasonArea), BorderLayout.CENTER);
        form.add(new JLabel("Incidencia: " + inc.id() + " · " + inc.description()), BorderLayout.NORTH);
        form.add(actorRow, BorderLayout.CENTER);
        form.add(noteRow, BorderLayout.SOUTH);

        int res = JOptionPane.showConfirmDialog(
                this,
                form,
                resolveMode ? "Resolver incidencia" : "Justificar incidencia",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );
        if (res != JOptionPane.OK_OPTION) return;

        String actor = actorField.getText().trim();
        String text = reasonArea.getText().trim();
        commandBus.execute(() -> {
            if (resolveMode) {
                gateway.resolveIncident(inc.id(), text, actor);
            } else {
                gateway.justifyIncident(inc.id(), text, actor);
            }
            SwingUtilities.invokeLater(() -> {
                feedbackBanner.showSuccess(
                        resolveMode ? "Incidencia resuelta." : "Incidencia justificada.",
                        inc.id() + " actualizada y trazada en auditoría."
                );
                loadIncidentsAsync();
                loadBoardAsync();
            });
        });
    }

    private void loadAuditAsync() {
        commandBus.executeAsync(() -> gateway.listAuditLogs(80), this::renderAudit);
    }

    private void renderAudit(List<AuditEntry> entries) {
        auditModel.setRowCount(0);
        for (AuditEntry e : entries) {
            auditModel.addRow(new Object[]{
                    UiFormatters.formatInstant(e.timestamp()),
                    e.actor(),
                    e.action(),
                    e.entityType(),
                    e.entityId(),
                    e.details()
            });
        }
    }

    private static LocalDate parseDateOrDefault(String raw, LocalDate fallback) {
        try {
            return raw != null && !raw.isBlank() ? LocalDate.parse(raw.trim()) : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static LocalDate parseDateOrThrow(String raw, String field) {
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Fecha inválida en '" + field + "'. Usa formato YYYY-MM-DD.");
        }
    }

    private static LocalDate parseOptionalDate(String raw, String field) {
        if (raw == null || raw.isBlank()) return null;
        return parseDateOrThrow(raw, field);
    }

    private static DefaultTableModel readOnlyModel(Object... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private record EmployeeItem(Employee employee) {
        @Override
        public String toString() {
            return employee.code() + " · " + employee.fullName() + " (" + employee.workCenter() + ")";
        }
    }

    private record EmployeeFilterItem(String employeeId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record FullSnapshot(
            HealthStatus health,
            List<Employee> employees,
            List<DailyAttendanceSummary> board,
            PeriodAttendanceReport report,
            List<Incident> incidents,
            List<AuditEntry> audits
    ) {
    }
}
