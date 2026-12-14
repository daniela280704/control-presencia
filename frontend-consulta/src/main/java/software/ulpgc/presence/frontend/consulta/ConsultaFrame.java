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
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

public class ConsultaFrame extends JFrame {

    private final PresenceGateway gateway;
    private final CommandBus commandBus;

    private final AppHeaderPanel headerPanel;
    private final FeedbackBanner feedbackBanner = new FeedbackBanner();
    private final JTabbedPane tabs = new JTabbedPane();
    private final CardLayout embeddedCards = new CardLayout();
    private final JPanel embeddedCardPanel = new JPanel(embeddedCards);
    private final boolean embeddedMode;
    private JPanel contentPanel;
    private Consumer<HealthStatus> onlineCallback;
    private Runnable offlineCallback;
    private IntConsumer submoduleListener = idx -> {};

    // Estado compartido
    private Map<String, Employee> employeeMap = new HashMap<>();
    private List<DailyAttendanceSummary> currentBoard = List.of();
    private List<DailyAttendanceSummary> filteredBoard = List.of();
    private List<Incident> currentIncidents = List.of();
    private final javax.swing.Timer autoSyncTimer;

    // Tab 1: Tablero diario
    private final DatePickerField boardDatePicker = new DatePickerField(LocalDate.now(), false, UiTheme.ACCENT_CONSULTA);
    private final JComboBox<CenterOption> boardCenterCombo = new JComboBox<>(new CenterOption[]{
            new CenterOption("ALL", "Todos los centros"),
            new CenterOption("OFICINA_CENTRAL", "Oficina Central"),
            new CenterOption("RESTAURANTE_ATLANTICO", "Restaurante Atlántico"),
            new CenterOption("HOSPITAL_INSULAR", "Hospital Insular")
    });
    private final JLabel kpiBoardTotal = new JLabel("0");
    private final JLabel kpiBoardPresent = new JLabel("0");
    private final JLabel kpiBoardIncidents = new JLabel("0");
    private final JLabel kpiBoardAbsent = new JLabel("0");
    private final DefaultTableModel boardModel = readOnlyModel(
            "Empleado", "Centro", "Horario / Tipo", "Estado", "Tramos esperados", "Trabajado / Esperado", "Desviación", "Incidencias");
    private final JTable boardTable = new ResponsiveTable(boardModel);

    // Tab 2: Periodo
    private final JComboBox<EmployeeItem> periodEmployeeCombo = new JComboBox<>();
    private final DatePickerField periodFromPicker = new DatePickerField(LocalDate.now().minusDays(5), false, UiTheme.ACCENT_CONSULTA);
    private final DatePickerField periodToPicker = new DatePickerField(LocalDate.now(), false, UiTheme.ACCENT_CONSULTA);
    private final JLabel kpiPeriodWorked = new JLabel("0h 00m");
    private final JLabel kpiPeriodDeviation = new JLabel("0h 00m");
    private final JLabel kpiPeriodDays = new JLabel("0");
    private final JLabel kpiPeriodGuards = new JLabel("0 / 0");
    private final DefaultTableModel periodModel = readOnlyModel(
            "Fecha", "Estado", "Regla de dominio", "Fichajes", "Esperado", "Trabajado", "Desviación", "Detalles / Alertas");
    private final JTable periodTable = new ResponsiveTable(periodModel);

    // Tab 3: Incidencias
    private final JComboBox<EmployeeFilterItem> incEmployeeCombo = new JComboBox<>();
    private final DatePickerField incFromPicker = new DatePickerField(null, true, UiTheme.ACCENT_CONSULTA);
    private final DatePickerField incToPicker = new DatePickerField(null, true, UiTheme.ACCENT_CONSULTA);
    private final JComboBox<IncidentTypeOption> incTypeCombo = new JComboBox<>(new IncidentTypeOption[]{
            new IncidentTypeOption(null, "Todos los tipos"),
            new IncidentTypeOption(IncidentType.LATE_ARRIVAL, "Entrada tardía"),
            new IncidentTypeOption(IncidentType.EARLY_DEPARTURE, "Salida anticipada"),
            new IncidentTypeOption(IncidentType.MISSING_CLOCK_OUT, "Salida pendiente"),
            new IncidentTypeOption(IncidentType.ABSENCE, "Ausencia"),
            new IncidentTypeOption(IncidentType.OVERTIME, "Horas extra"),
            new IncidentTypeOption(IncidentType.UNSCHEDULED_CLOCK, "Fichaje fuera de horario")
    });
    private final JComboBox<IncidentStatusOption> incStatusCombo = new JComboBox<>(new IncidentStatusOption[]{
            new IncidentStatusOption(null, "Todos los estados"),
            new IncidentStatusOption(IncidentStatus.OPEN, "Abierta"),
            new IncidentStatusOption(IncidentStatus.JUSTIFIED, "Justificada"),
            new IncidentStatusOption(IncidentStatus.RESOLVED, "Resuelta")
    });
    private final DefaultTableModel incidentsModel = readOnlyModel(
            "ID", "Fecha", "Empleado", "Tipo", "Estado", "Descripción", "Desviación", "Justificación / Responsable");
    private final JTable incidentsTable = new ResponsiveTable(incidentsModel);

    // Tab 4: Auditoría
    private final DefaultTableModel auditModel = readOnlyModel(
            "Marca temporal", "Actor", "Acción", "Entidad", "ID", "Detalle");
    private final JTable auditTable = new ResponsiveTable(auditModel);

    public ConsultaFrame(PresenceGateway gateway) {
        this(gateway, false);
    }

    private ConsultaFrame(PresenceGateway gateway, boolean embedded) {
        super("App 2 · Consulta de Presencia e Incidencias — Control de Presencia");
        this.gateway = gateway;
        this.embeddedMode = embedded;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        this.headerPanel = new AppHeaderPanel(
                "CI",
                "Consulta de Presencia e Incidencias",
                "App 2 · Tablero diario, periodos, justificaciones y auditoría",
                gateway.baseUrl(),
                UiTheme.ACCENT_CONSULTA,
                this::refreshAllAsync
        );
        this.onlineCallback = headerPanel::setHealthOnline;
        this.offlineCallback = headerPanel::setHealthOffline;

        buildLayout(embedded);
        if (!embedded) {
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            UiTheme.applyResponsiveWindowBounds(this, 1340, 820, 860, 640);
            this.autoSyncTimer = UiTheme.attachAutoSync(this, this::refreshSilentlyAsync, 8000);
        } else {
            this.autoSyncTimer = null;
        }
        refreshAllAsync();
    }

    public static PresenceModuleView createModuleView(PresenceGateway gateway) {
        ConsultaFrame host = new ConsultaFrame(gateway, true);
        return new PresenceModuleView() {
            @Override
            public String moduleKey() { return "CONSULTA"; }

            @Override
            public String moduleTitle() { return "Consulta e Incidencias"; }

            @Override
            public String moduleSubtitle() { return "Tablero diario, periodos, justificaciones y auditoría"; }

            @Override
            public String moduleBadge() { return "CI"; }

            @Override
            public Color moduleAccent() { return UiTheme.ACCENT_CONSULTA; }

            @Override
            public List<String> submoduleNames() {
                return List.of(
                        "Tablero de Presencia",
                        "Persona y Periodo",
                        "Incidencias y Justificaciones",
                        "Trazabilidad y Auditoría"
                );
            }

            @Override
            public void selectSubmodule(int index) { host.navigateToSubmodule(index, false); }

            @Override
            public void setSubmoduleSelectionListener(IntConsumer listener) {
                host.submoduleListener = listener != null ? listener : i -> {};
            }

            @Override
            public JComponent component() { return host.contentPanel; }

            @Override
            public void setHealthCallbacks(Consumer<HealthStatus> onOnline, Runnable onOffline) {
                host.onlineCallback = onOnline != null ? onOnline : h -> {};
                host.offlineCallback = onOffline != null ? onOffline : () -> {};
            }

            @Override
            public void loadInitialDataSync() { host.loadInitialDataSync(); }

            @Override
            public void refreshSilently() { host.refreshSilentlyAsync(); }

            @Override
            public void disposeModule() { host.dispose(); }
        };
    }

    private void buildLayout(boolean embedded) {
        contentPanel = new JPanel(new BorderLayout(0, 12));
        contentPanel.setBackground(UiTheme.BG);
        contentPanel.setBorder(new EmptyBorder(14, 20, 18, 20));
        contentPanel.add(feedbackBanner, BorderLayout.NORTH);

        JScrollPane sub0 = UiTheme.wrapCardScroll(buildBoardTab());
        JScrollPane sub1 = UiTheme.wrapCardScroll(buildPeriodTab());
        JScrollPane sub2 = UiTheme.wrapCardScroll(buildIncidentsTab());
        JScrollPane sub3 = UiTheme.wrapCardScroll(buildAuditTab());

        if (embedded) {
            embeddedCardPanel.setBackground(UiTheme.BG);
            embeddedCardPanel.add(sub0, "0");
            embeddedCardPanel.add(sub1, "1");
            embeddedCardPanel.add(sub2, "2");
            embeddedCardPanel.add(sub3, "3");
            embeddedCards.show(embeddedCardPanel, "0");
            contentPanel.add(embeddedCardPanel, BorderLayout.CENTER);
        } else {
            UiTheme.styleTabs(tabs, UiTheme.ACCENT_CONSULTA);
            tabs.addTab("Tablero de Presencia", sub0);
            tabs.addTab("Persona y Periodo", sub1);
            tabs.addTab("Incidencias y Justificaciones", sub2);
            tabs.addTab("Trazabilidad y Auditoría", sub3);
            tabs.addChangeListener(e -> {
                feedbackBanner.clear();
                refreshSilentlyAsync();
            });
            contentPanel.add(tabs, BorderLayout.CENTER);

            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(UiTheme.BG);
            root.add(headerPanel, BorderLayout.NORTH);
            root.add(contentPanel, BorderLayout.CENTER);
            setContentPane(root);
        }
    }

    private void navigateToSubmodule(int index, boolean notifyExternal) {
        feedbackBanner.clear();
        if (embeddedMode) {
            embeddedCards.show(embeddedCardPanel, String.valueOf(index));
            if (notifyExternal) {
                submoduleListener.accept(index);
            }
            refreshSilentlyAsync();
        } else {
            tabs.setSelectedIndex(index);
        }
    }

    private JPanel buildBoardTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        // Barra superior de filtros
        JPanel controls = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(8));
        controls.add(UiTheme.fieldLabel("Fecha:"));
        boardDatePicker.addChangeListener(this::loadBoardAsync);
        controls.add(boardDatePicker);
        controls.add(UiTheme.fieldLabel("Centro:"));
        boardCenterCombo.addActionListener(e -> renderBoardTable());
        controls.add(boardCenterCombo);

        JButton btnQuery = UiTheme.primaryButton("Consultar fecha", UiTheme.ACCENT_CONSULTA);
        btnQuery.addActionListener(e -> loadBoardAsync());
        controls.add(btnQuery);

        // KPIs con altura garantizada para que nunca se aplasten al redimensionar
        JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
        kpis.setOpaque(false);
        kpis.setPreferredSize(new Dimension(600, 102));
        kpis.setMinimumSize(new Dimension(400, 102));
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 106));
        kpis.add(UiTheme.createKpiCard("Personas evaluadas", kpiBoardTotal, "Equipo consultado", UiTheme.TEXT));
        kpis.add(UiTheme.createKpiCard("Presentes / Completados", kpiBoardPresent, "Incluye guardias activas", UiTheme.SUCCESS));
        kpis.add(UiTheme.createKpiCard("Retrasos / Incidencias", kpiBoardIncidents, "Requieren seguimiento", UiTheme.WARNING));
        kpis.add(UiTheme.createKpiCard("Ausentes", kpiBoardAbsent, "Sin fichaje en jornada", UiTheme.DANGER));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(controls);
        top.add(Box.createVerticalStrut(12));
        top.add(kpis);

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                controls.revalidate();
                top.revalidate();
                panel.revalidate();
            }
        });

        // Tabla
        UiTheme.styleTable(boardTable);
        boardTable.getColumnModel().getColumn(3).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(boardTable, 195, 155, 225, 130, 220, 140, 95, 115);
        boardTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openSelectedEmployeePeriod();
                }
            }
        });

        JPanel tableCard = UiTheme.createCard("Estado de presencia del equipo", "Doble clic sobre una fila para abrir su informe de periodo");
        tableCard.add(UiTheme.wrapTableFullHeight(boardTable), BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPeriodTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        JPanel controls = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(8));
        controls.add(UiTheme.fieldLabel("Empleado:"));
        periodEmployeeCombo.setPreferredSize(new Dimension(240, 32));
        controls.add(periodEmployeeCombo);
        controls.add(UiTheme.fieldLabel("Desde:"));
        controls.add(periodFromPicker);
        controls.add(UiTheme.fieldLabel("Hasta:"));
        controls.add(periodToPicker);

        JButton btnLoad = UiTheme.primaryButton("Generar resumen", UiTheme.ACCENT_CONSULTA);
        btnLoad.addActionListener(e -> loadPeriodAsync());
        controls.add(btnLoad);

        JButton btnCsv = UiTheme.outlineButton("Exportar CSV");
        btnCsv.addActionListener(e -> exportPeriodReport("csv"));
        controls.add(btnCsv);

        JButton btnJson = UiTheme.outlineButton("Exportar JSON");
        btnJson.addActionListener(e -> exportPeriodReport("json"));
        controls.add(btnJson);

        JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
        kpis.setOpaque(false);
        kpis.setPreferredSize(new Dimension(600, 102));
        kpis.setMinimumSize(new Dimension(400, 102));
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 106));
        kpis.add(UiTheme.createKpiCard("Horas trabajadas", kpiPeriodWorked, "Total computable", UiTheme.TEXT));
        kpis.add(UiTheme.createKpiCard("Desviación acumulada", kpiPeriodDeviation, "Trabajado vs esperado", UiTheme.ACCENT_CONSULTA));
        kpis.add(UiTheme.createKpiCard("Días con presencia", kpiPeriodDays, "Jornadas con asistencia", UiTheme.SUCCESS));
        kpis.add(UiTheme.createKpiCard("Guardias / Festivos", kpiPeriodGuards, "Guardias / Festivos", UiTheme.PURPLE));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(controls);
        top.add(Box.createVerticalStrut(12));
        top.add(kpis);

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                controls.revalidate();
                top.revalidate();
                panel.revalidate();
            }
        });

        UiTheme.styleTable(periodTable);
        periodTable.getColumnModel().getColumn(1).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(periodTable, 95, 125, 175, 175, 90, 95, 95, 260);
        JPanel tableCard = UiTheme.createCard("Desglose diario del periodo", "Cálculo de horas, desviaciones, salientes de guardia y cobertura en festivos");
        tableCard.add(UiTheme.wrapTableFullHeight(periodTable), BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildIncidentsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        JPanel controls = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
        controls.setBackground(UiTheme.SURFACE);
        controls.setBorder(UiTheme.cardBorder(8));
        controls.add(UiTheme.fieldLabel("Empleado:"));
        incEmployeeCombo.setPreferredSize(new Dimension(210, 30));
        controls.add(incEmployeeCombo);
        controls.add(UiTheme.fieldLabel("Desde:"));
        controls.add(incFromPicker);
        controls.add(UiTheme.fieldLabel("Hasta:"));
        controls.add(incToPicker);
        controls.add(UiTheme.fieldLabel("Tipo:"));
        controls.add(incTypeCombo);
        controls.add(UiTheme.fieldLabel("Estado:"));
        controls.add(incStatusCombo);

        JButton btnFilter = UiTheme.primaryButton("Aplicar filtros", UiTheme.ACCENT_CONSULTA);
        btnFilter.addActionListener(e -> loadIncidentsAsync());
        controls.add(btnFilter);

        // Barra de acciones (Justificar / Resolver)
        JPanel actions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);
        JButton btnJustify = UiTheme.primaryButton("Justificar incidencia seleccionada", UiTheme.ACCENT_CONSULTA);
        btnJustify.addActionListener(e -> handleIncidentAction(false));
        JButton btnResolve = UiTheme.outlineButton("Marcar como resuelta");
        btnResolve.addActionListener(e -> handleIncidentAction(true));
        actions.add(btnJustify);
        actions.add(btnResolve);

        UiTheme.styleTable(incidentsTable);
        incidentsTable.getColumnModel().getColumn(4).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(incidentsTable, 110, 95, 195, 130, 105, 280, 90, 200);

        JPanel tableCard = UiTheme.createCard(
                "Gestión de incidencias y justificaciones auditables",
                "Idea propia: justifica o resuelve incidencias con trazabilidad sin alterar los fichajes originales"
        );
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(UiTheme.wrapTableFullHeight(incidentsTable), BorderLayout.CENTER);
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
        UiTheme.configureColumnWidths(auditTable, 145, 130, 175, 130, 110, 440);

        JPanel card = UiTheme.createCard(
                "Registro de auditoría y trazabilidad",
                "Historial persistente de fichajes, cambios de horario, asignaciones, festivos y justificaciones"
        );
        card.add(UiTheme.wrapTableFullHeight(auditTable), BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    public void selectTab(int index) {
        tabs.setSelectedIndex(index);
    }

    public void refreshAllAsync() {
        commandBus.executeAsync(this::fetchFullSnapshot, this::applyFullSnapshot);
    }

    public void refreshSilentlyAsync() {
        new SwingWorker<FullSnapshot, Void>() {
            @Override
            protected FullSnapshot doInBackground() {
                return fetchFullSnapshot();
            }

            @Override
            protected void done() {
                try {
                    applyFullSnapshot(get());
                } catch (Exception ignored) {
                    offlineCallback.run();
                }
            }
        }.execute();
    }

    private FullSnapshot fetchFullSnapshot() {
        HealthStatus health = gateway.checkHealth();
        List<Employee> employees = gateway.listEmployees();
        LocalDate boardDate = boardDatePicker.getDate() != null ? boardDatePicker.getDate() : LocalDate.now();
        List<DailyAttendanceSummary> board = gateway.getCurrentPresenceBoard(boardDate);

        EmployeeFilterItem empSel = (EmployeeFilterItem) incEmployeeCombo.getSelectedItem();
        String incEmpId = empSel != null ? empSel.employeeId() : null;
        IncidentTypeOption typeOpt = (IncidentTypeOption) incTypeCombo.getSelectedItem();
        IncidentStatusOption statusOpt = (IncidentStatusOption) incStatusCombo.getSelectedItem();
        List<Incident> incidents = gateway.listIncidents(
                incEmpId,
                incFromPicker.getDate(),
                incToPicker.getDate(),
                typeOpt != null ? typeOpt.type() : null,
                statusOpt != null ? statusOpt.status() : null
        );
        List<AuditEntry> audits = gateway.listAuditLogs(80);

        Object periodSel = periodEmployeeCombo.getSelectedItem();
        String candidateId = periodSel instanceof EmployeeItem ei ? ei.employee().id()
                : (employees.isEmpty() ? null : employees.get(0).id());
        String periodEmpId = (candidateId != null && employees.stream().anyMatch(e -> e.id().equals(candidateId)))
                ? candidateId
                : (employees.isEmpty() ? null : employees.get(0).id());
        PeriodAttendanceReport report = periodEmpId == null ? null : gateway.getPeriodReport(
                periodEmpId,
                periodFromPicker.getDate() != null ? periodFromPicker.getDate() : LocalDate.now().minusDays(5),
                periodToPicker.getDate() != null ? periodToPicker.getDate() : LocalDate.now()
        );
        return new FullSnapshot(health, employees, board, report, incidents, audits);
    }

    private void applyFullSnapshot(FullSnapshot snapshot) {
        onlineCallback.accept(snapshot.health());
        applyEmployees(snapshot.employees());
        currentBoard = snapshot.board();
        renderBoardTable();
        if (snapshot.report() != null) {
            renderPeriodReport(snapshot.report());
        }
        renderIncidents(snapshot.incidents());
        renderAudit(snapshot.audits());
    }

    public void loadInitialDataSync() {
        HealthStatus health = gateway.checkHealth();
        List<Employee> employees = gateway.listEmployees();
        List<DailyAttendanceSummary> board = gateway.getCurrentPresenceBoard(LocalDate.now());
        List<Incident> incidents = gateway.listIncidents(null, null, null, null, null);
        List<AuditEntry> audits = gateway.listAuditLogs(80);
        PeriodAttendanceReport report = employees.isEmpty() ? null : gateway.getPeriodReport(
                employees.get(0).id(), LocalDate.now().minusDays(5), LocalDate.now());

        onlineCallback.accept(health);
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
        Object prevPeriod = periodEmployeeCombo.getSelectedItem();
        String prevPeriodId = prevPeriod instanceof EmployeeItem ei ? ei.employee().id() : null;
        EmployeeFilterItem prevInc = (EmployeeFilterItem) incEmployeeCombo.getSelectedItem();
        String prevIncId = prevInc != null ? prevInc.employeeId() : null;

        employeeMap = new HashMap<>();
        DefaultComboBoxModel<EmployeeItem> periodModelCombo = new DefaultComboBoxModel<>();
        DefaultComboBoxModel<EmployeeFilterItem> incFilterModel = new DefaultComboBoxModel<>();
        EmployeeFilterItem allFilter = new EmployeeFilterItem(null, "Todos los empleados");
        incFilterModel.addElement(allFilter);

        EmployeeItem selectedPeriodItem = null;
        EmployeeFilterItem selectedIncItem = allFilter;
        for (Employee emp : employees) {
            employeeMap.put(emp.id(), emp);
            EmployeeItem pItem = new EmployeeItem(emp);
            EmployeeFilterItem fItem = new EmployeeFilterItem(emp.id(), emp.code() + " · " + emp.fullName());
            periodModelCombo.addElement(pItem);
            incFilterModel.addElement(fItem);
            if (emp.id().equals(prevPeriodId)) {
                selectedPeriodItem = pItem;
            }
            if (emp.id().equals(prevIncId)) {
                selectedIncItem = fItem;
            }
        }
        periodEmployeeCombo.setModel(periodModelCombo);
        if (selectedPeriodItem != null) {
            periodEmployeeCombo.setSelectedItem(selectedPeriodItem);
        }
        incEmployeeCombo.setModel(incFilterModel);
        incEmployeeCombo.setSelectedItem(selectedIncItem);
    }

    @Override
    public void dispose() {
        if (autoSyncTimer != null) {
            autoSyncTimer.stop();
        }
        super.dispose();
    }

    private void loadBoardAsync() {
        LocalDate date = boardDatePicker.getDate() != null ? boardDatePicker.getDate() : LocalDate.now();
        commandBus.executeAsync(
                () -> gateway.getCurrentPresenceBoard(date),
                board -> {
                    currentBoard = board;
                    renderBoardTable();
                }
        );
    }

    private void renderBoardTable() {
        CenterOption centerOpt = (CenterOption) boardCenterCombo.getSelectedItem();
        String center = centerOpt != null ? centerOpt.code() : "ALL";
        filteredBoard = currentBoard.stream()
                .filter(r -> "ALL".equals(center) || center.equals(r.workCenter()))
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
                    UiFormatters.workCenterLabel(r.workCenter()),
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
            feedbackBanner.showError("Selección requerida:", "Selecciona una fila de empleado en el tablero para inspeccionar su periodo.");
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
            navigateToSubmodule(1, true);
            loadPeriodAsync();
        }
    }

    private void loadPeriodAsync() {
        Object sel = periodEmployeeCombo.getSelectedItem();
        if (!(sel instanceof EmployeeItem item)) return;
        LocalDate from = periodFromPicker.getDate() != null ? periodFromPicker.getDate() : LocalDate.now().minusDays(5);
        LocalDate to = periodToPicker.getDate() != null ? periodToPicker.getDate() : LocalDate.now();
        commandBus.executeAsync(
                () -> gateway.getPeriodReport(item.employee().id(), from, to),
                this::renderPeriodReport
        );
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
                    .map(c -> UiFormatters.clockEventTypeLabel(c.type()) + " " + UiFormatters.formatTime(c.timestamp()))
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
                    UiFormatters.ruleAppliedLabel(d.ruleApplied()),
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
        LocalDate from = periodFromPicker.getDate() != null ? periodFromPicker.getDate() : LocalDate.now().minusDays(5);
        LocalDate to = periodToPicker.getDate() != null ? periodToPicker.getDate() : LocalDate.now();
        commandBus.executeAsync(
                () -> gateway.exportReport(item.employee().id(), from, to, format),
                content -> {
                    JFileChooser chooser = new JFileChooser();
                    chooser.setSelectedFile(new java.io.File("informe-" + item.employee().code() + "-" + from + "." + format));
                    if (chooser.showSaveDialog(SwingUtilities.getWindowAncestor(contentPanel)) == JFileChooser.APPROVE_OPTION) {
                        try {
                            Files.writeString(chooser.getSelectedFile().toPath(), content, StandardCharsets.UTF_8);
                            feedbackBanner.showSuccess("Informe " + format.toUpperCase() + " exportado.",
                                    "Guardado en " + chooser.getSelectedFile().getName());
                        } catch (IOException io) {
                            feedbackBanner.showError(io);
                        }
                    }
                }
        );
    }

    private void loadIncidentsAsync() {
        EmployeeFilterItem empSel = (EmployeeFilterItem) incEmployeeCombo.getSelectedItem();
        String empId = empSel != null ? empSel.employeeId() : null;
        LocalDate from = incFromPicker.getDate();
        LocalDate to = incToPicker.getDate();
        IncidentTypeOption typeOpt = (IncidentTypeOption) incTypeCombo.getSelectedItem();
        IncidentStatusOption statusOpt = (IncidentStatusOption) incStatusCombo.getSelectedItem();
        IncidentType type = typeOpt != null ? typeOpt.type() : null;
        IncidentStatus status = statusOpt != null ? statusOpt.status() : null;

        commandBus.executeAsync(
                () -> gateway.listIncidents(empId, from, to, type, status),
                this::renderIncidents
        );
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
            feedbackBanner.showError("Selección requerida:", "Selecciona una incidencia en la tabla para " + (resolveMode ? "resolverla." : "justificarla."));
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
        noteRow.add(new JLabel(resolveMode ? "Nota de resolución:" : "Motivo de la justificación:"), BorderLayout.NORTH);
        noteRow.add(new JScrollPane(reasonArea), BorderLayout.CENTER);
        form.add(new JLabel("Incidencia: " + inc.id() + " · " + inc.description()), BorderLayout.NORTH);
        form.add(actorRow, BorderLayout.CENTER);
        form.add(noteRow, BorderLayout.SOUTH);

        int res = JOptionPane.showConfirmDialog(
                SwingUtilities.getWindowAncestor(contentPanel),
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
                    UiFormatters.auditActorLabel(e.actor()),
                    UiFormatters.auditActionLabel(e.action()),
                    UiFormatters.auditEntityLabel(e.entityType()),
                    e.entityId(),
                    UiFormatters.formatAuditDetails(e.details())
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
            return employee.code() + " · " + employee.fullName() + " (" + UiFormatters.workCenterLabel(employee.workCenter()) + ")";
        }
    }

    private record CenterOption(String code, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record IncidentTypeOption(IncidentType type, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record IncidentStatusOption(IncidentStatus status, String label) {
        @Override
        public String toString() {
            return label;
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
