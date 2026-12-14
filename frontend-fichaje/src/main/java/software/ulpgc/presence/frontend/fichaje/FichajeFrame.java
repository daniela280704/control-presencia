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
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class FichajeFrame extends JFrame {

    private static final DateTimeFormatter CLOCK_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter CLOCK_DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", new Locale("es", "ES"));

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

    private final JLabel clockTimeLabel = new JLabel("00:00:00", SwingConstants.CENTER);
    private final JLabel clockDateLabel = new JLabel("", SwingConstants.CENTER);
    private final JComboBox<EmployeeItem> employeeCombo = new JComboBox<>();
    private final JComboBox<OriginItem> originCombo = new JComboBox<>();
    private final JCheckBox manualTimeCheck = new JCheckBox("Usar fecha/hora manual");
    private final DateTimePickerField manualDateTimePicker = new DateTimePickerField(LocalDateTime.now().withNano(0), UiTheme.ACCENT_FICHAJE);
    private final JTextField notesField = new JTextField();

    private final JLabel quickStatusLabel = new JLabel("-");
    private final JLabel quickInfoLabel = new JLabel("Selecciona una persona para ver su estado del día.");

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
    private boolean updatingCombos = false;
    private final Timer clockTimer;
    private final Timer autoSyncTimer;

    public FichajeFrame(PresenceGateway gateway) {
        this(gateway, false);
    }

    private FichajeFrame(PresenceGateway gateway, boolean embedded) {
        super("App 1 · Terminal de Registro de Asistencia — Control de Presencia");
        this.gateway = gateway;
        this.embeddedMode = embedded;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        for (ClockOrigin origin : ClockOrigin.values()) {
            originCombo.addItem(new OriginItem(origin));
        }

        this.headerPanel = new AppHeaderPanel(
                "CP",
                "Terminal de Registro de Asistencia",
                "App 1 · Entradas, salidas y estado en tiempo real",
                gateway.baseUrl(),
                UiTheme.ACCENT_FICHAJE,
                this::refreshAllAsync
        );
        this.onlineCallback = headerPanel::setHealthOnline;
        this.offlineCallback = headerPanel::setHealthOffline;

        buildLayout(embedded);
        this.clockTimer = new Timer(1000, e -> updateClockDisplay());
        updateClockDisplay();
        clockTimer.start();

        if (!embedded) {
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            UiTheme.applyResponsiveWindowBounds(this, 1080, 780, 620, 620);
            this.autoSyncTimer = UiTheme.attachAutoSync(this, this::refreshSilentlyAsync, 8000);
        } else {
            this.autoSyncTimer = null;
        }

        refreshAllAsync();
    }

    public static PresenceModuleView createModuleView(PresenceGateway gateway) {
        FichajeFrame host = new FichajeFrame(gateway, true);
        return new PresenceModuleView() {
            @Override
            public String moduleKey() { return "FICHAJE"; }

            @Override
            public String moduleTitle() { return "Registro de Asistencia"; }

            @Override
            public String moduleSubtitle() { return "Entradas, salidas y estado en tiempo real"; }

            @Override
            public String moduleBadge() { return "CP"; }

            @Override
            public Color moduleAccent() { return UiTheme.ACCENT_FICHAJE; }

            @Override
            public List<String> submoduleNames() {
                return List.of("Registrar fichaje", "Estado y últimos fichajes");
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
        contentPanel.setBorder(new EmptyBorder(14, 18, 16, 18));
        contentPanel.add(feedbackBanner, BorderLayout.NORTH);

        JScrollPane sub0 = UiTheme.wrapCardScroll(buildKioskTab());
        JScrollPane sub1 = UiTheme.wrapCardScroll(buildStatusAndHistoryTab());

        if (embedded) {
            embeddedCardPanel.setBackground(UiTheme.BG);
            embeddedCardPanel.add(sub0, "0");
            embeddedCardPanel.add(sub1, "1");
            embeddedCards.show(embeddedCardPanel, "0");
            contentPanel.add(embeddedCardPanel, BorderLayout.CENTER);
        } else {
            UiTheme.styleTabs(tabs, UiTheme.ACCENT_FICHAJE);
            tabs.addTab("Registrar fichaje", sub0);
            tabs.addTab("Estado actual y últimos fichajes", sub1);
            tabs.addChangeListener(e -> refreshSilentlyAsync());
            contentPanel.add(tabs, BorderLayout.CENTER);

            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(UiTheme.BG);
            root.add(headerPanel, BorderLayout.NORTH);
            root.add(contentPanel, BorderLayout.CENTER);
            setContentPane(root);
        }
    }

    private void navigateToSubmodule(int index, boolean notifyExternal) {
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

    private JPanel buildKioskTab() {
        JPanel outer = new JPanel(new BorderLayout(0, 14));
        outer.setBackground(UiTheme.BG);
        outer.setBorder(new EmptyBorder(12, 4, 4, 4));

        JPanel card = UiTheme.createCard(null, null);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Reloj digital moderno con degradado y esquinas redondeadas
        JPanel clockBox = new JPanel(new BorderLayout(0, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(0, 0, new Color(0x1E293B), getWidth(), getHeight(), new Color(0x312E81));
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        clockBox.setOpaque(false);
        clockBox.setBorder(new EmptyBorder(18, 16, 18, 16));
        clockBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        clockBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        clockTimeLabel.setForeground(Color.WHITE);
        clockTimeLabel.setFont(new Font("Consolas", Font.BOLD, 36));
        clockDateLabel.setForeground(new Color(0xC7D2FE));
        clockDateLabel.setFont(UiTheme.FONT_SMALL);
        clockBox.add(clockTimeLabel, BorderLayout.CENTER);
        clockBox.add(clockDateLabel, BorderLayout.SOUTH);
        stack.add(clockBox);
        stack.add(Box.createVerticalStrut(14));

        // Estado rápido del empleado seleccionado
        JPanel quickBar = new JPanel(new BorderLayout(10, 0));
        quickBar.setBackground(UiTheme.SURFACE_ALT);
        quickBar.setBorder(UiTheme.cardBorder(10));
        quickBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        quickBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickInfoLabel.setFont(UiTheme.FONT_SMALL);
        quickInfoLabel.setForeground(UiTheme.TEXT_MUTED);
        quickStatusLabel.setOpaque(true);
        quickStatusLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        quickStatusLabel.setBorder(new EmptyBorder(4, 12, 4, 12));
        applyBadgeStyle(quickStatusLabel, null);
        quickBar.add(quickInfoLabel, BorderLayout.CENTER);
        quickBar.add(quickStatusLabel, BorderLayout.EAST);
        stack.add(quickBar);
        stack.add(Box.createVerticalStrut(14));

        // Empleado y origen
        JPanel row1 = new JPanel(new GridLayout(1, 2, 12, 0));
        row1.setOpaque(false);
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JPanel empCol = new JPanel(new BorderLayout(0, 4));
        empCol.setOpaque(false);
        empCol.add(UiTheme.fieldLabel("Persona / Empleado"), BorderLayout.NORTH);
        employeeCombo.setMinimumSize(new Dimension(120, 32));
        employeeCombo.setPreferredSize(new Dimension(220, 32));
        employeeCombo.addActionListener(e -> {
            if (!updatingCombos) {
                loadSelectedEmployeeSummaryAsync();
            }
        });
        empCol.add(employeeCombo, BorderLayout.CENTER);

        JPanel origCol = new JPanel(new BorderLayout(0, 4));
        origCol.setOpaque(false);
        origCol.add(UiTheme.fieldLabel("Origen del fichaje"), BorderLayout.NORTH);
        originCombo.setMinimumSize(new Dimension(100, 32));
        originCombo.setPreferredSize(new Dimension(160, 32));
        origCol.add(originCombo, BorderLayout.CENTER);

        row1.add(empCol);
        row1.add(origCol);
        stack.add(row1);
        stack.add(Box.createVerticalStrut(12));

        // Fecha/hora manual con selector calendario + hora
        manualTimeCheck.setOpaque(false);
        manualTimeCheck.setFont(UiTheme.FONT_BOLD);
        manualTimeCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        manualDateTimePicker.setEnabled(false);
        manualDateTimePicker.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        manualDateTimePicker.setAlignmentX(Component.LEFT_ALIGNMENT);
        manualDateTimePicker.addDateChangeListener(() -> {
            if (manualTimeCheck.isSelected()) {
                loadSelectedEmployeeSummaryAsync();
            }
        });
        manualTimeCheck.addActionListener(e -> {
            manualDateTimePicker.setEnabled(manualTimeCheck.isSelected());
            loadSelectedEmployeeSummaryAsync();
        });
        stack.add(manualTimeCheck);
        stack.add(Box.createVerticalStrut(4));
        stack.add(manualDateTimePicker);
        stack.add(Box.createVerticalStrut(12));

        // Observación
        stack.add(alignLeft(UiTheme.fieldLabel("Observación")));
        stack.add(Box.createVerticalStrut(4));
        notesField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        notesField.setAlignmentX(Component.LEFT_ALIGNMENT);
        notesField.putClientProperty("JTextField.placeholderText", "Opcional · Ej. Inicio jornada, relevo guardia...");
        stack.add(notesField);
        stack.add(Box.createVerticalStrut(16));

        // Botones principales: Entrada y Salida (Patrón Command)
        JPanel buttons = new JPanel(new GridLayout(1, 2, 12, 0));
        buttons.setOpaque(false);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton btnIn = UiTheme.primaryButton("Fichar Entrada", UiTheme.SUCCESS);
        btnIn.addActionListener(e -> commandBus.execute(() -> submitClockEvent(ClockEventType.IN)));

        JButton btnOut = UiTheme.dangerButton("Fichar Salida");
        btnOut.addActionListener(e -> commandBus.execute(() -> submitClockEvent(ClockEventType.OUT)));

        buttons.add(btnIn);
        buttons.add(btnOut);
        stack.add(buttons);
        stack.add(Box.createVerticalStrut(14));

        // Acceso rápido al detalle y últimos fichajes
        JPanel footerTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footerTools.setOpaque(false);
        footerTools.setAlignmentX(Component.LEFT_ALIGNMENT);
        footerTools.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JButton btnViewDetail = UiTheme.outlineButton("Ver estado y últimos fichajes →");
        btnViewDetail.addActionListener(e -> navigateToSubmodule(1, true));
        footerTools.add(btnViewDetail);
        stack.add(footerTools);

        card.add(stack, BorderLayout.NORTH);
        outer.add(card, BorderLayout.NORTH);
        return outer;
    }

    private JPanel buildStatusAndHistoryTab() {
        JPanel col = new JPanel(new BorderLayout(0, 14));
        col.setBackground(UiTheme.BG);
        col.setBorder(new EmptyBorder(12, 4, 4, 4));

        // Card 1: Estado actual de presencia
        JPanel stateCard = UiTheme.createCard("Estado actual de presencia", null);
        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);
        summaryHeaderLabel.setFont(UiTheme.FONT_SMALL);
        summaryHeaderLabel.setForeground(UiTheme.TEXT_MUTED);

        statusBadgeLabel.setOpaque(true);
        statusBadgeLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statusBadgeLabel.setBorder(new EmptyBorder(5, 14, 5, 14));
        applyBadgeStyle(statusBadgeLabel, null);

        topRow.add(summaryHeaderLabel, BorderLayout.CENTER);
        topRow.add(statusBadgeLabel, BorderLayout.EAST);

        JPanel metrics = new JPanel(new GridLayout(2, 2, 10, 10));
        metrics.setOpaque(false);
        metrics.add(createMiniBox("Centro de trabajo", centerValueLabel));
        metrics.add(createMiniBox("Horario asignado", scheduleValueLabel));
        metrics.add(createMiniBox("Regla aplicada", ruleValueLabel));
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
        dayClocksArea.setLineWrap(true);
        dayClocksArea.setWrapStyleWord(true);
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

        JPanel stateInner = new JPanel(new BorderLayout(0, 10));
        stateInner.setOpaque(false);
        stateInner.add(topRow, BorderLayout.NORTH);
        stateInner.add(metrics, BorderLayout.CENTER);
        stateInner.add(details, BorderLayout.SOUTH);
        stateCard.add(stateInner, BorderLayout.CENTER);

        // Card 2: Últimos fichajes a altura completa (un único scroll de página)
        JPanel tableCard = UiTheme.createCard("Últimos fichajes del sistema", "Historial persistente de entradas y salidas");
        JTable table = new ResponsiveTable(recentEventsModel);
        UiTheme.styleTable(table);
        table.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(table, 135, 200, 90, 95, 160, 220);
        tableCard.add(UiTheme.wrapTableFullHeight(table), BorderLayout.CENTER);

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
            return manualDateTimePicker.getDate();
        }
        return LocalDate.now();
    }

    private void submitClockEvent(ClockEventType type) {
        Employee emp = selectedEmployee();
        if (emp == null) {
            throw new IllegalStateException("Debes seleccionar un empleado para fichar.");
        }
        String ts = manualTimeCheck.isSelected() ? manualDateTimePicker.getIsoString() : null;
        OriginItem originItem = (OriginItem) originCombo.getSelectedItem();
        ClockOrigin origin = originItem != null ? originItem.origin() : ClockOrigin.KIOSK;
        String notes = notesField.getText().trim();

        var response = gateway.registerClockEvent(new RegisterClockPayload(
                emp.id(),
                type.name(),
                ts != null && !ts.isBlank() ? ts : null,
                origin.name(),
                notes
        ));

        SwingUtilities.invokeLater(() -> {
            notesField.setText("");
            String eventTitle = response.event().type() == ClockEventType.IN
                    ? "Entrada registrada:"
                    : "Salida registrada:";
            feedbackBanner.showSuccess(
                    eventTitle,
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
            onlineCallback.accept(snapshot.health());
            applyEmployees(snapshot.employees());
            renderRecentEvents(snapshot.events());
            loadSelectedEmployeeSummaryAsync();
        });
    }

    public void refreshSilentlyAsync() {
        Employee currentEmp = selectedEmployee();
        LocalDate activeDate = resolveActiveDate();
        new SwingWorker<SilentSnapshot, Void>() {
            @Override
            protected SilentSnapshot doInBackground() {
                HealthStatus health = gateway.checkHealth();
                List<Employee> employees = gateway.listEmployees();
                List<ClockEvent> events = gateway.listClockEvents(null, null, null, 15);
                String targetId = currentEmp != null ? currentEmp.id()
                        : (employees.isEmpty() ? null : employees.get(0).id());
                DailyAttendanceSummary summary = null;
                if (targetId != null && employees.stream().anyMatch(e -> e.id().equals(targetId))) {
                    summary = gateway.getDailySummary(targetId, activeDate);
                }
                return new SilentSnapshot(health, employees, events, summary);
            }

            @Override
            protected void done() {
                try {
                    SilentSnapshot snap = get();
                    onlineCallback.accept(snap.health());
                    applyEmployees(snap.employees());
                    renderRecentEvents(snap.events());
                    if (snap.summary() != null) {
                        renderSummary(snap.summary());
                    }
                } catch (Exception ignored) {
                    offlineCallback.run();
                }
            }
        }.execute();
    }

    public void loadInitialDataSync() {
        HealthStatus health = gateway.checkHealth();
        List<Employee> employees = gateway.listEmployees();
        List<ClockEvent> events = gateway.listClockEvents(null, null, null, 15);
        DailyAttendanceSummary summary = employees.isEmpty()
                ? null
                : gateway.getDailySummary(employees.get(0).id(), LocalDate.now());

        onlineCallback.accept(health);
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
        updatingCombos = true;
        try {
            employeeCombo.setModel(model);
            if (toSelect != null) {
                employeeCombo.setSelectedItem(toSelect);
            }
        } finally {
            updatingCombos = false;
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
        String workedText = UiFormatters.formatMinutes(s.workedMinutes()) + " / " + UiFormatters.formatMinutes(s.expectedMinutes());
        quickInfoLabel.setText(s.employeeCode() + " · " + s.employeeName() + " (" + s.date() + ") · " + workedText);
        applyBadgeStyle(quickStatusLabel, s.status());

        summaryHeaderLabel.setText(s.employeeCode() + " · " + s.employeeName() + " · Fecha evaluada: " + s.date());
        applyBadgeStyle(statusBadgeLabel, s.status());
        centerValueLabel.setText(UiFormatters.workCenterLabel(s.workCenter()));
        scheduleValueLabel.setText(s.scheduleName() != null
                ? s.scheduleName() + " (" + UiFormatters.scheduleTypeLabel(s.scheduleType()) + ")"
                : "Sin horario asignado");
        ruleValueLabel.setText(s.ruleApplied() != null ? s.ruleApplied() : "-");
        workedValueLabel.setText(workedText + "  (" + UiFormatters.formatDeviation(s.deviationMinutes()) + ")");
        slotsValueLabel.setText(UiFormatters.formatSlots(s.expectedSlots()));

        if (s.clockEvents() == null || s.clockEvents().isEmpty()) {
            dayClocksArea.setText("Sin fichajes registrados para esta fecha.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (ClockEvent ev : s.clockEvents()) {
                sb.append(ev.type() == ClockEventType.IN ? "Entrada " : "Salida  ")
                        .append(UiFormatters.formatTime(ev.timestamp()))
                        .append(" · ").append(UiFormatters.clockOriginLabel(ev.origin()))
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

    private void applyBadgeStyle(JLabel badge, PresenceStatus status) {
        badge.setText(UiFormatters.presenceStatusLabel(status));
        if (status == null) {
            badge.setBackground(UiTheme.SURFACE_ALT);
            badge.setForeground(UiTheme.TEXT_MUTED);
            return;
        }
        switch (status) {
            case PRESENT, COMPLETED -> {
                badge.setBackground(UiTheme.SUCCESS_BG);
                badge.setForeground(UiTheme.SUCCESS);
            }
            case ON_GUARD -> {
                badge.setBackground(UiTheme.PURPLE_BG);
                badge.setForeground(UiTheme.PURPLE);
            }
            case LATE, EARLY_DEPARTURE -> {
                badge.setBackground(UiTheme.WARNING_BG);
                badge.setForeground(UiTheme.WARNING);
            }
            case ABSENT, INCIDENT, PENDING_CLOCK_OUT -> {
                badge.setBackground(UiTheme.DANGER_BG);
                badge.setForeground(UiTheme.DANGER);
            }
            default -> {
                badge.setBackground(UiTheme.INFO_BG);
                badge.setForeground(UiTheme.INFO);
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
                    UiFormatters.clockEventTypeLabel(ev.type()),
                    UiFormatters.clockOriginLabel(ev.origin()),
                    UiFormatters.workCenterLabel(ev.workCenter()),
                    ev.notes() != null && !ev.notes().isBlank() ? ev.notes() : "-"
            });
        }
    }

    @Override
    public void dispose() {
        clockTimer.stop();
        if (autoSyncTimer != null) {
            autoSyncTimer.stop();
        }
        super.dispose();
    }

    private record EmployeeItem(Employee employee) {
        @Override
        public String toString() {
            return employee.code() + " · " + employee.fullName() + " (" + UiFormatters.workCenterLabel(employee.workCenter()) + ")";
        }
    }

    private record OriginItem(ClockOrigin origin) {
        @Override
        public String toString() {
            return UiFormatters.clockOriginLabel(origin);
        }
    }

    private record InitialSnapshot(HealthStatus health, List<Employee> employees, List<ClockEvent> events) {
    }

    private record SilentSnapshot(
            HealthStatus health,
            List<Employee> employees,
            List<ClockEvent> events,
            DailyAttendanceSummary summary
    ) {
    }
}
