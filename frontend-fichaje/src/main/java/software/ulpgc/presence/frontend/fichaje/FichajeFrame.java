package software.ulpgc.presence.frontend.fichaje;

import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.frontend.common.command.CommandBus;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.RegisterClockPayload;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.*;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FichajeFrame extends JFrame {

    private static final DateTimeFormatter CLOCK_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter CLOCK_DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", new Locale("es", "ES"));
    private static final DateTimeFormatter ISO_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final PresenceGateway gateway;
    private final CommandBus commandBus;

    private final AppHeaderPanel headerPanel;
    private final FeedbackBanner feedbackBanner = new FeedbackBanner();

    private final JLabel clockTimeLabel = new JLabel("00:00:00", SwingConstants.CENTER);
    private final JLabel clockDateLabel = new JLabel("", SwingConstants.CENTER);
    private final JComboBox<EmployeeItem> employeeCombo = new JComboBox<>();
    private final JComboBox<ClockOrigin> originCombo = new JComboBox<>(ClockOrigin.values());
    private final JCheckBox manualTimeCheck = new JCheckBox("Usar fecha/hora manual (pruebas reproducibles)");
    private final JTextField manualTimeField = new JTextField();
    private final JTextField notesField = new JTextField();

    private final JLabel summaryHeaderLabel = new JLabel("Selecciona una persona");
    private final JLabel statusBadgeLabel = new JLabel("-");
    private final JLabel centerValueLabel = new JLabel("-");
    private final JLabel scheduleValueLabel = new JLabel("-");
    private final JLabel ruleValueLabel = new JLabel("-");
    private final JLabel workedValueLabel = new JLabel("-");
    private final JLabel slotsValueLabel = new JLabel("-");
    private final JTextArea dayClocksArea = new JTextArea(4, 30);
    private final JTextArea incidentsArea = new JTextArea(3, 30);

    private final DefaultTableModel recentEventsModel = new DefaultTableModel(
            new Object[]{"Fecha y hora", "Empleado", "Tipo", "Origen", "Centro", "Notas"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private Map<String, Employee> employeeMap = new HashMap<>();
    private final Timer clockTimer;

    public FichajeFrame(PresenceGateway gateway) {
        super("App 1 · Terminal de Registro de Asistencia — Control de Presencia");
        this.gateway = gateway;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        this.headerPanel = new AppHeaderPanel(
                "CP",
                "Terminal de Registro de Asistencia",
                "App 1 (Swing) · Entradas, salidas y estado en tiempo real",
                gateway.baseUrl(),
                UiTheme.ACCENT_FICHAJE,
                this::refreshAllAsync
        );

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(1060, 700));
        setLocationRelativeTo(null);

        buildLayout();
        this.clockTimer = new Timer(1000, e -> updateClockDisplay());
        updateClockDisplay();
        clockTimer.start();

        refreshAllAsync();
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG);
        root.add(headerPanel, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(16, 20, 18, 20));
        content.add(feedbackBanner, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        body.add(buildKioskPanel(), BorderLayout.WEST);
        body.add(buildRightColumn(), BorderLayout.CENTER);

        content.add(body, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildKioskPanel() {
        JPanel card = UiTheme.createCard(null, null);
        card.setPreferredSize(new Dimension(420, 620));
        card.setBorder(new CompoundBorder(
                new LineBorder(UiTheme.ACCENT_FICHAJE, 2, true),
                new EmptyBorder(16, 16, 16, 16)
        ));

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Reloj digital
        JPanel clockBox = new JPanel(new BorderLayout(0, 4));
        clockBox.setBackground(new Color(0x0F3D3E));
        clockBox.setBorder(new EmptyBorder(18, 14, 18, 14));
        clockBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        clockBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        clockTimeLabel.setForeground(Color.WHITE);
        clockTimeLabel.setFont(new Font("Consolas", Font.BOLD, 34));
        clockDateLabel.setForeground(new Color(0x99F6E4));
        clockDateLabel.setFont(UiTheme.FONT_SMALL);
        clockBox.add(clockTimeLabel, BorderLayout.CENTER);
        clockBox.add(clockDateLabel, BorderLayout.SOUTH);
        stack.add(clockBox);
        stack.add(Box.createVerticalStrut(16));

        // Empleado
        stack.add(alignLeft(UiTheme.fieldLabel("Persona / Empleado")));
        stack.add(Box.createVerticalStrut(4));
        employeeCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        employeeCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        employeeCombo.addActionListener(e -> loadSelectedEmployeeSummaryAsync());
        stack.add(employeeCombo);
        stack.add(Box.createVerticalStrut(12));

        // Origen
        stack.add(alignLeft(UiTheme.fieldLabel("Origen del fichaje")));
        stack.add(Box.createVerticalStrut(4));
        originCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        originCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        stack.add(originCombo);
        stack.add(Box.createVerticalStrut(12));

        // Fecha/hora manual
        manualTimeCheck.setText("Usar fecha/hora manual");
        manualTimeCheck.setOpaque(false);
        manualTimeCheck.setFont(UiTheme.FONT_BOLD);
        manualTimeCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        manualTimeField.setText(LocalDateTime.now().withNano(0).format(ISO_DT_FMT));
        manualTimeField.setFont(UiTheme.FONT_MONO);
        manualTimeField.setEnabled(false);
        manualTimeField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        manualTimeField.setAlignmentX(Component.LEFT_ALIGNMENT);
        manualTimeCheck.addActionListener(e -> {
            manualTimeField.setEnabled(manualTimeCheck.isSelected());
            if (manualTimeCheck.isSelected() && manualTimeField.getText().isBlank()) {
                manualTimeField.setText(LocalDateTime.now().withNano(0).format(ISO_DT_FMT));
            }
            loadSelectedEmployeeSummaryAsync();
        });
        stack.add(manualTimeCheck);
        stack.add(Box.createVerticalStrut(4));
        stack.add(manualTimeField);
        stack.add(Box.createVerticalStrut(12));

        // Notas
        stack.add(alignLeft(UiTheme.fieldLabel("Observación (opcional)")));
        stack.add(Box.createVerticalStrut(4));
        notesField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        notesField.setAlignmentX(Component.LEFT_ALIGNMENT);
        notesField.putClientProperty("JTextField.placeholderText", "Ej. Inicio jornada, relevo guardia...");
        stack.add(notesField);
        stack.add(Box.createVerticalStrut(16));

        // Botones IN / OUT (Patrón Command)
        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton btnIn = UiTheme.primaryButton("Fichar Entrada (IN)", UiTheme.SUCCESS);
        btnIn.addActionListener(e -> commandBus.execute(() -> submitClockEvent(ClockEventType.IN)));

        JButton btnOut = UiTheme.dangerButton("Fichar Salida (OUT)");
        btnOut.addActionListener(e -> commandBus.execute(() -> submitClockEvent(ClockEventType.OUT)));

        buttons.add(btnIn);
        buttons.add(btnOut);
        stack.add(buttons);
        stack.add(Box.createVerticalStrut(18));

        // Verificador rápido de errores de contrato
        JPanel errBox = new JPanel(new GridLayout(3, 1, 0, 8));
        errBox.setBackground(UiTheme.SURFACE_ALT);
        errBox.setBorder(UiTheme.cardBorder(12));
        errBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        errBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 128));

        JLabel errTitle = UiTheme.fieldLabel("Pruebas rápidas de errores de contrato");
        JButton btn404 = UiTheme.outlineButton("Probar persona inexistente (404)");
        btn404.addActionListener(e -> commandBus.execute(() ->
                gateway.registerClockEvent(new RegisterClockPayload("emp-inexistente-999", "IN", null, "KIOSK", "Prueba 404"))));

        JButton btn422 = UiTheme.outlineButton("Probar fecha fuera de periodo (422)");
        btn422.addActionListener(e -> commandBus.execute(() -> {
            Employee selected = selectedEmployee();
            String id = selected != null ? selected.id() : "emp-oficina-01";
            gateway.registerClockEvent(new RegisterClockPayload(id, "IN", "2020-01-10T08:00:00", "KIOSK", "Prueba 422"));
        }));

        errBox.add(errTitle);
        errBox.add(btn404);
        errBox.add(btn422);
        stack.add(errBox);
        stack.add(Box.createVerticalGlue());

        card.add(stack, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildRightColumn() {
        JPanel col = new JPanel(new BorderLayout(0, 16));
        col.setOpaque(false);

        // Card 1: Estado actual de presencia
        JPanel stateCard = UiTheme.createCard("Estado actual de presencia", null);
        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);
        summaryHeaderLabel.setFont(UiTheme.FONT_SMALL);
        summaryHeaderLabel.setForeground(UiTheme.TEXT_MUTED);

        statusBadgeLabel.setOpaque(true);
        statusBadgeLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statusBadgeLabel.setBorder(new EmptyBorder(5, 14, 5, 14));
        applyStatusBadgeStyle(null);

        topRow.add(summaryHeaderLabel, BorderLayout.WEST);
        topRow.add(statusBadgeLabel, BorderLayout.EAST);

        JPanel metrics = new JPanel(new GridLayout(2, 2, 10, 10));
        metrics.setOpaque(false);
        metrics.add(createMiniBox("Centro de trabajo", centerValueLabel));
        metrics.add(createMiniBox("Horario asignado", scheduleValueLabel));
        metrics.add(createMiniBox("Regla de dominio aplicada", ruleValueLabel));
        metrics.add(createMiniBox("Trabajado / Esperado", workedValueLabel));

        JPanel details = new JPanel(new BorderLayout(0, 8));
        details.setOpaque(false);

        JPanel slotsRow = new JPanel(new BorderLayout(8, 2));
        slotsRow.setOpaque(false);
        slotsRow.add(UiTheme.fieldLabel("Tramos esperados del día"), BorderLayout.NORTH);
        slotsValueLabel.setFont(UiTheme.FONT_BOLD);
        slotsValueLabel.setForeground(UiTheme.TEXT);
        slotsRow.add(slotsValueLabel, BorderLayout.CENTER);

        JPanel logsSplit = new JPanel(new GridLayout(1, 2, 10, 0));
        logsSplit.setOpaque(false);

        dayClocksArea.setEditable(false);
        dayClocksArea.setFont(UiTheme.FONT_MONO);
        dayClocksArea.setBackground(UiTheme.SURFACE_ALT);
        dayClocksArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        incidentsArea.setEditable(false);
        incidentsArea.setLineWrap(true);
        incidentsArea.setWrapStyleWord(true);
        incidentsArea.setFont(UiTheme.FONT_SMALL);
        incidentsArea.setBackground(UiTheme.WARNING_BG);
        incidentsArea.setForeground(UiTheme.WARNING);
        incidentsArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        JPanel p1 = new JPanel(new BorderLayout(0, 4));
        p1.setOpaque(false);
        p1.add(UiTheme.fieldLabel("Fichajes del día"), BorderLayout.NORTH);
        p1.add(new JScrollPane(dayClocksArea), BorderLayout.CENTER);

        JPanel p2 = new JPanel(new BorderLayout(0, 4));
        p2.setOpaque(false);
        p2.add(UiTheme.fieldLabel("Incidencias / Alertas"), BorderLayout.NORTH);
        p2.add(new JScrollPane(incidentsArea), BorderLayout.CENTER);

        logsSplit.add(p1);
        logsSplit.add(p2);

        details.add(slotsRow, BorderLayout.NORTH);
        details.add(logsSplit, BorderLayout.CENTER);

        JPanel stateInner = new JPanel(new BorderLayout(0, 12));
        stateInner.setOpaque(false);
        stateInner.add(topRow, BorderLayout.NORTH);
        stateInner.add(metrics, BorderLayout.CENTER);
        stateInner.add(details, BorderLayout.SOUTH);
        stateCard.add(stateInner, BorderLayout.CENTER);

        // Card 2: Últimos fichajes
        JPanel tableCard = UiTheme.createCard("Últimos fichajes del sistema", "Registro persistente trazable (SQLite + log diario append-only)");
        JTable table = new JTable(recentEventsModel);
        UiTheme.styleTable(table);
        table.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(130);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        table.getColumnModel().getColumn(2).setPreferredWidth(85);
        table.getColumnModel().getColumn(3).setPreferredWidth(85);
        table.getColumnModel().getColumn(4).setPreferredWidth(150);
        table.getColumnModel().getColumn(5).setPreferredWidth(190);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(600, 230));
        tableCard.add(scroll, BorderLayout.CENTER);

        col.add(stateCard, BorderLayout.NORTH);
        col.add(tableCard, BorderLayout.CENTER);
        return col;
    }

    private JPanel createMiniBox(String title, JLabel valueLabel) {
        JPanel box = new JPanel(new BorderLayout(0, 3));
        box.setBackground(UiTheme.SURFACE_ALT);
        box.setBorder(UiTheme.cardBorder(10));
        box.add(UiTheme.fieldLabel(title), BorderLayout.NORTH);
        valueLabel.setFont(UiTheme.FONT_BOLD);
        valueLabel.setForeground(UiTheme.TEXT);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private JComponent alignLeft(JComponent comp) {
        comp.setAlignmentX(Component.LEFT_ALIGNMENT);
        return comp;
    }

    private void updateClockDisplay() {
        LocalDateTime now = LocalDateTime.now();
        clockTimeLabel.setText(now.format(CLOCK_TIME_FMT));
        String dateText = now.format(CLOCK_DATE_FMT);
        clockDateLabel.setText(Character.toUpperCase(dateText.charAt(0)) + dateText.substring(1));
    }

    private Employee selectedEmployee() {
        Object item = employeeCombo.getSelectedItem();
        return item instanceof EmployeeItem ei ? ei.employee() : null;
    }

    private LocalDate resolveActiveDate() {
        if (manualTimeCheck.isSelected()) {
            String raw = manualTimeField.getText().trim();
            if (raw.length() >= 10) {
                try {
                    return LocalDate.parse(raw.substring(0, 10));
                } catch (Exception ignored) {
                }
            }
        }
        return LocalDate.now();
    }

    private void submitClockEvent(ClockEventType type) {
        Employee emp = selectedEmployee();
        if (emp == null) {
            throw new IllegalStateException("Debes seleccionar un empleado para fichar.");
        }
        String ts = manualTimeCheck.isSelected() ? manualTimeField.getText().trim() : null;
        ClockOrigin origin = (ClockOrigin) originCombo.getSelectedItem();
        String notes = notesField.getText().trim();

        var response = gateway.registerClockEvent(new RegisterClockPayload(
                emp.id(),
                type.name(),
                ts != null && !ts.isBlank() ? ts : null,
                origin != null ? origin.name() : ClockOrigin.KIOSK.name(),
                notes
        ));

        SwingUtilities.invokeLater(() -> {
            notesField.setText("");
            feedbackBanner.showSuccess(
                    "Fichaje registrado (" + response.event().type() + ")",
                    emp.fullName() + " · " + UiFormatters.formatDateTime(response.event().timestamp())
                            + " · Estado: " + UiFormatters.presenceStatusLabel(response.dailySummary().status())
            );
            renderSummary(response.dailySummary());
        });

        List<ClockEvent> latest = gateway.listClockEvents(null, null, null, 15);
        SwingUtilities.invokeLater(() -> renderRecentEvents(latest));
    }

    public void refreshAllAsync() {
        commandBus.executeAsync(() -> {
            HealthStatus health = gateway.checkHealth();
            List<Employee> employees = gateway.listEmployees();
            List<ClockEvent> events = gateway.listClockEvents(null, null, null, 15);
            return new InitialSnapshot(health, employees, events);
        }, snapshot -> {
            headerPanel.setHealthOnline(snapshot.health());
            applyEmployees(snapshot.employees());
            renderRecentEvents(snapshot.events());
            loadSelectedEmployeeSummaryAsync();
        });
    }

    public void loadInitialDataSync() {
        HealthStatus health = gateway.checkHealth();
        List<Employee> employees = gateway.listEmployees();
        List<ClockEvent> events = gateway.listClockEvents(null, null, null, 15);
        DailyAttendanceSummary summary = employees.isEmpty()
                ? null
                : gateway.getDailySummary(employees.get(0).id(), LocalDate.now());

        headerPanel.setHealthOnline(health);
        applyEmployees(employees);
        renderRecentEvents(events);
        if (summary != null) {
            renderSummary(summary);
        }
    }

    private void applyEmployees(List<Employee> employees) {
        String previousId = selectedEmployee() != null ? selectedEmployee().id() : null;
        employeeMap = new HashMap<>();
        DefaultComboBoxModel<EmployeeItem> model = new DefaultComboBoxModel<>();
        EmployeeItem toSelect = null;
        for (Employee emp : employees) {
            employeeMap.put(emp.id(), emp);
            EmployeeItem item = new EmployeeItem(emp);
            model.addElement(item);
            if (emp.id().equals(previousId)) {
                toSelect = item;
            }
        }
        employeeCombo.setModel(model);
        if (toSelect != null) {
            employeeCombo.setSelectedItem(toSelect);
        }
    }

    private void loadSelectedEmployeeSummaryAsync() {
        Employee emp = selectedEmployee();
        if (emp == null) return;
        LocalDate date = resolveActiveDate();
        commandBus.executeAsync(
                () -> gateway.getDailySummary(emp.id(), date),
                this::renderSummary
        );
    }

    private void renderSummary(DailyAttendanceSummary s) {
        summaryHeaderLabel.setText(s.employeeCode() + " · " + s.employeeName() + " · Fecha evaluada: " + s.date());
        applyStatusBadgeStyle(s.status());
        centerValueLabel.setText(s.workCenter());
        scheduleValueLabel.setText(s.scheduleName() != null
                ? s.scheduleName() + " (" + UiFormatters.scheduleTypeLabel(s.scheduleType()) + ")"
                : "Sin horario asignado");
        ruleValueLabel.setText(s.ruleApplied() != null ? s.ruleApplied() : "-");
        workedValueLabel.setText(UiFormatters.formatMinutes(s.workedMinutes()) + " / " + UiFormatters.formatMinutes(s.expectedMinutes())
                + "  (" + UiFormatters.formatDeviation(s.deviationMinutes()) + ")");
        slotsValueLabel.setText(UiFormatters.formatSlots(s.expectedSlots()));

        if (s.clockEvents() == null || s.clockEvents().isEmpty()) {
            dayClocksArea.setText("Sin fichajes registrados para esta fecha.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (ClockEvent ev : s.clockEvents()) {
                sb.append(ev.type() == ClockEventType.IN ? "[ENTRADA] " : "[SALIDA ] ")
                        .append(UiFormatters.formatTime(ev.timestamp()))
                        .append(" · ").append(ev.origin())
                        .append(ev.notes() != null && !ev.notes().isBlank() ? " · " + ev.notes() : "")
                        .append('\n');
            }
            dayClocksArea.setText(sb.toString().trim());
        }

        if (s.incidents() == null || s.incidents().isEmpty()) {
            incidentsArea.setBackground(UiTheme.SUCCESS_BG);
            incidentsArea.setForeground(UiTheme.SUCCESS);
            incidentsArea.setText(s.notes() != null && !s.notes().isBlank()
                    ? s.notes()
                    : "Sin incidencias abiertas para esta jornada.");
        } else {
            incidentsArea.setBackground(UiTheme.WARNING_BG);
            incidentsArea.setForeground(UiTheme.WARNING);
            StringBuilder sb = new StringBuilder();
            for (Incident inc : s.incidents()) {
                sb.append("• ").append(UiFormatters.incidentTypeLabel(inc.type()))
                        .append(" (").append(UiFormatters.incidentStatusLabel(inc.status())).append("): ")
                        .append(inc.description()).append('\n');
            }
            incidentsArea.setText(sb.toString().trim());
        }
    }

    private void applyStatusBadgeStyle(PresenceStatus status) {
        statusBadgeLabel.setText(UiFormatters.presenceStatusLabel(status));
        if (status == null) {
            statusBadgeLabel.setBackground(UiTheme.SURFACE_ALT);
            statusBadgeLabel.setForeground(UiTheme.TEXT_MUTED);
            return;
        }
        switch (status) {
            case PRESENT, COMPLETED -> {
                statusBadgeLabel.setBackground(UiTheme.SUCCESS_BG);
                statusBadgeLabel.setForeground(UiTheme.SUCCESS);
            }
            case ON_GUARD -> {
                statusBadgeLabel.setBackground(UiTheme.PURPLE_BG);
                statusBadgeLabel.setForeground(UiTheme.PURPLE);
            }
            case LATE, EARLY_DEPARTURE -> {
                statusBadgeLabel.setBackground(UiTheme.WARNING_BG);
                statusBadgeLabel.setForeground(UiTheme.WARNING);
            }
            case ABSENT, INCIDENT, PENDING_CLOCK_OUT -> {
                statusBadgeLabel.setBackground(UiTheme.DANGER_BG);
                statusBadgeLabel.setForeground(UiTheme.DANGER);
            }
            default -> {
                statusBadgeLabel.setBackground(UiTheme.INFO_BG);
                statusBadgeLabel.setForeground(UiTheme.INFO);
            }
        }
    }

    private void renderRecentEvents(List<ClockEvent> events) {
        recentEventsModel.setRowCount(0);
        for (ClockEvent ev : events) {
            Employee emp = employeeMap.get(ev.employeeId());
            String empLabel = emp != null ? emp.code() + " · " + emp.fullName() : ev.employeeId();
            recentEventsModel.addRow(new Object[]{
                    UiFormatters.formatDateTime(ev.timestamp()),
                    empLabel,
                    ev.type().name(),
                    ev.origin().name(),
                    ev.workCenter(),
                    ev.notes() != null && !ev.notes().isBlank() ? ev.notes() : "-"
            });
        }
    }

    @Override
    public void dispose() {
        clockTimer.stop();
        super.dispose();
    }

    private record EmployeeItem(Employee employee) {
        @Override
        public String toString() {
            return employee.code() + " · " + employee.fullName() + " (" + employee.workCenter() + ")";
        }
    }

    private record InitialSnapshot(HealthStatus health, List<Employee> employees, List<ClockEvent> events) {
    }
}
