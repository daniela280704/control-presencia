package software.ulpgc.presence.frontend.horarios;

import software.ulpgc.presence.domain.model.*;
import software.ulpgc.presence.frontend.common.command.CommandBus;
import software.ulpgc.presence.frontend.common.port.GatewayPayloads.*;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class HorariosFrame extends JFrame {

    private static final String VIEW_LIST = "LIST";
    private static final String VIEW_FORM = "FORM";
    private static final String VIEW_EMP_FORM = "EMP_FORM";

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

    private List<Employee> employees = List.of();
    private List<Schedule> schedules = List.of();
    private List<ShiftException> shiftExceptions = List.of();
    private List<Holiday> holidays = List.of();
    private Map<String, Employee> employeeMap = new HashMap<>();
    private Map<String, Schedule> scheduleMap = new HashMap<>();
    private String editingScheduleId = null;
    private final javax.swing.Timer autoSyncTimer;

    // Tab 1: Horarios (vistas separadas Listado / Formulario)
    private final CardLayout schedulesCards = new CardLayout();
    private final JPanel schedulesCardPanel = new JPanel(schedulesCards);
    private final JLabel formTitleLabel = new JLabel("Definir nuevo horario");
    private final Map<ScheduleType, JButton> presetButtons = new EnumMap<>(ScheduleType.class);
    private final JTextField schCodeField = new JTextField();
    private final JComboBox<ScheduleType> schTypeCombo = new JComboBox<>(ScheduleType.values());
    private final JTextField schNameField = new JTextField();
    private final JTextField schCenterField = new JTextField("OFICINA_CENTRAL");
    private final JSpinner schGraceSpinner = new JSpinner(new SpinnerNumberModel(10, 0, 120, 5));
    private final JTextField schDescField = new JTextField();
    private final Map<DayOfWeek, JCheckBox> dayChecks = new LinkedHashMap<>();
    private final DefaultTableModel slotsModel = new DefaultTableModel(
            new Object[]{"Etiqueta", "Hora inicio", "Hora fin", "Día sig."}, 0
    ) {
        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return columnIndex == 3 ? Boolean.class : String.class;
        }
    };
    private final JTable slotsTable = new JTable(slotsModel);
    private final JButton btnSaveSchedule = UiTheme.primaryButton("Guardar horario", UiTheme.ACCENT_HORARIOS);
    private final DefaultTableModel schedulesTableModel = readOnlyModel(
            "Código", "Nombre", "Tipo", "Centro", "Días", "Cortesía", "Tramos horarios");
    private final JTable schedulesTable = new ResponsiveTable(schedulesTableModel);

    // Tab 2: Empleados y Asignaciones (vistas separadas)
    private final CardLayout assignmentsCards = new CardLayout();
    private final JPanel assignmentsCardPanel = new JPanel(assignmentsCards);
    private final JComboBox<EmployeeItem> asnEmployeeCombo = new JComboBox<>();
    private final JComboBox<ScheduleItem> asnScheduleCombo = new JComboBox<>();
    private final DatePickerField asnStartPicker = new DatePickerField(LocalDate.now(), false, UiTheme.ACCENT_HORARIOS);
    private final DatePickerField asnEndPicker = new DatePickerField(LocalDate.now().plusDays(180), false, UiTheme.ACCENT_HORARIOS);
    private final JTextField asnNotesField = new JTextField();
    private final JTextField empCodeField = new JTextField();
    private final JTextField empNameField = new JTextField();
    private final JComboBox<String> empCenterCombo = new JComboBox<>(
            new String[]{"OFICINA_CENTRAL", "RESTAURANTE_ATLANTICO", "HOSPITAL_INSULAR"});
    private final JTextField empDeptField = new JTextField();
    private final JTextField empRoleField = new JTextField();
    private final DefaultTableModel assignmentsModel = readOnlyModel(
            "ID", "Empleado", "Horario", "Desde", "Hasta", "Notas");
    private final JTable assignmentsTable = new ResponsiveTable(assignmentsModel);

    // Tab 3: Guardias y Excepciones (vistas separadas)
    private final CardLayout exceptionsCards = new CardLayout();
    private final JPanel exceptionsCardPanel = new JPanel(exceptionsCards);
    private final JComboBox<EmployeeItem> excEmployeeCombo = new JComboBox<>();
    private final DatePickerField excDatePicker = new DatePickerField(LocalDate.now(), false, UiTheme.ACCENT_HORARIOS);
    private final JComboBox<ShiftExceptionType> excTypeCombo = new JComboBox<>(ShiftExceptionType.values());
    private final JTextField excSlotLabelField = new JTextField("Guardia 24h Urgencias");
    private final TimePickerField excSlotStartPicker = new TimePickerField(LocalTime.of(8, 0), false);
    private final TimePickerField excSlotEndPicker = new TimePickerField(LocalTime.of(8, 0), false);
    private final JCheckBox excMidnightCheck = new JCheckBox("Cruza medianoche al día siguiente", true);
    private final JTextField excReasonField = new JTextField();
    private final DefaultTableModel exceptionsModel = readOnlyModel(
            "Fecha", "Empleado", "Tipo", "Tramo específico", "Motivo");
    private final JTable exceptionsTable = new ResponsiveTable(exceptionsModel);

    // Tab 4: Festivos (vistas separadas)
    private final CardLayout holidaysCards = new CardLayout();
    private final JPanel holidaysCardPanel = new JPanel(holidaysCards);
    private final DatePickerField holDatePicker = new DatePickerField(LocalDate.now().plusDays(14), false, UiTheme.ACCENT_HORARIOS);
    private final JTextField holNameField = new JTextField();
    private final JComboBox<String> holCenterCombo = new JComboBox<>(
            new String[]{"ALL", "OFICINA_CENTRAL", "RESTAURANTE_ATLANTICO", "HOSPITAL_INSULAR"});
    private final DefaultTableModel holidaysModel = readOnlyModel("Fecha", "Festivo", "Centro / Ámbito");
    private final JTable holidaysTable = new ResponsiveTable(holidaysModel);

    public HorariosFrame(PresenceGateway gateway) {
        this(gateway, false);
    }

    private HorariosFrame(PresenceGateway gateway, boolean embedded) {
        super("App 3 · Definición de Horarios, Turnos y Guardias — Control de Presencia");
        this.gateway = gateway;
        this.embeddedMode = embedded;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        this.headerPanel = new AppHeaderPanel(
                "HG",
                "Administración de Horarios, Turnos y Guardias",
                "App 3 · Horario corrido, partido, turnos rotatorios, guardias y festivos",
                gateway.baseUrl(),
                UiTheme.ACCENT_HORARIOS,
                this::refreshAllAsync
        );
        this.onlineCallback = headerPanel::setHealthOnline;
        this.offlineCallback = headerPanel::setHealthOffline;

        schTypeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof ScheduleType st) {
                    setText(UiFormatters.scheduleTypeLabel(st));
                }
                return this;
            }
        });
        excTypeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof ShiftExceptionType et) {
                    setText(UiFormatters.exceptionTypeLabel(et));
                }
                return this;
            }
        });
        DefaultListCellRenderer centerRenderer = new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value != null) {
                    setText(UiFormatters.workCenterLabel(value.toString()));
                }
                return this;
            }
        };
        empCenterCombo.setRenderer(centerRenderer);
        holCenterCombo.setRenderer(centerRenderer);

        buildLayout(embedded);
        applyPreset(ScheduleType.CONTINUOUS);
        if (!embedded) {
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            UiTheme.applyResponsiveWindowBounds(this, 1180, 780, 640, 600);
            this.autoSyncTimer = UiTheme.attachAutoSync(this, this::refreshSilentlyAsync, 8000);
        } else {
            this.autoSyncTimer = null;
        }
        refreshAllAsync();
    }

    public static PresenceModuleView createModuleView(PresenceGateway gateway) {
        HorariosFrame host = new HorariosFrame(gateway, true);
        return new PresenceModuleView() {
            @Override
            public String moduleKey() { return "HORARIOS"; }

            @Override
            public String moduleTitle() { return "Horarios y Guardias"; }

            @Override
            public String moduleSubtitle() { return "Horario corrido, partido, turnos rotatorios, guardias y festivos"; }

            @Override
            public String moduleBadge() { return "HG"; }

            @Override
            public Color moduleAccent() { return UiTheme.ACCENT_HORARIOS; }

            @Override
            public List<String> submoduleNames() {
                return List.of(
                        "Horarios y Reglas",
                        "Empleados y Asignaciones",
                        "Turnos, Guardias y Excepciones",
                        "Calendario de Festivos"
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
        contentPanel.setBorder(new EmptyBorder(14, 18, 16, 18));
        contentPanel.add(feedbackBanner, BorderLayout.NORTH);

        JPanel sub0 = buildSchedulesTab();
        JPanel sub1 = buildAssignmentsTab();
        JPanel sub2 = buildExceptionsTab();
        JPanel sub3 = buildHolidaysTab();

        if (embedded) {
            embeddedCardPanel.setBackground(UiTheme.BG);
            embeddedCardPanel.add(sub0, "0");
            embeddedCardPanel.add(sub1, "1");
            embeddedCardPanel.add(sub2, "2");
            embeddedCardPanel.add(sub3, "3");
            embeddedCards.show(embeddedCardPanel, "0");
            contentPanel.add(embeddedCardPanel, BorderLayout.CENTER);
        } else {
            UiTheme.styleTabs(tabs, UiTheme.ACCENT_HORARIOS);
            tabs.addTab("Horarios y Reglas", sub0);
            tabs.addTab("Empleados y Asignaciones", sub1);
            tabs.addTab("Turnos, Guardias y Excepciones", sub2);
            tabs.addTab("Calendario de Festivos", sub3);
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

    // ==================== TAB 1: HORARIOS ====================

    private JPanel buildSchedulesTab() {
        schedulesCardPanel.setBackground(UiTheme.BG);
        schedulesCardPanel.setBorder(new EmptyBorder(12, 4, 4, 4));
        schedulesCardPanel.add(UiTheme.wrapCardScroll(buildSchedulesListView()), VIEW_LIST);
        schedulesCardPanel.add(UiTheme.wrapCardScroll(buildScheduleFormView()), VIEW_FORM);
        schedulesCards.show(schedulesCardPanel, VIEW_LIST);
        return schedulesCardPanel;
    }

    private JPanel buildSchedulesListView() {
        JPanel listCard = UiTheme.createCard(
                "Horarios configurados",
                "Selecciona un horario para editarlo o eliminarlo, o pulsa Nuevo horario para crear uno"
        );

        JPanel actions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);

        JButton btnNew = UiTheme.primaryButton("+ Nuevo horario", UiTheme.ACCENT_HORARIOS);
        btnNew.addActionListener(e -> {
            setEditMode(null);
            applyPreset(ScheduleType.CONTINUOUS);
            schedulesCards.show(schedulesCardPanel, VIEW_FORM);
        });

        JButton btnEdit = UiTheme.outlineButton("Editar");
        btnEdit.addActionListener(e -> editSelectedSchedule());

        JButton btnDelete = UiTheme.dangerButton("Eliminar");
        btnDelete.addActionListener(e -> deleteSelectedSchedule());

        actions.add(btnNew);
        actions.add(btnEdit);
        actions.add(btnDelete);

        UiTheme.styleTable(schedulesTable);
        schedulesTable.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(schedulesTable, 120, 220, 135, 165, 160, 80, 320);
        schedulesTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editSelectedSchedule();
                }
            }
        });

        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(UiTheme.wrapTableFullHeight(schedulesTable), BorderLayout.CENTER);
        listCard.add(inner, BorderLayout.CENTER);
        return listCard;
    }

    private JPanel buildScheduleFormView() {
        JPanel formCard = new JPanel(new BorderLayout(0, 12));
        formCard.setBackground(UiTheme.SURFACE);
        formCard.setBorder(UiTheme.cardBorder(16));

        formTitleLabel.setFont(UiTheme.FONT_SECTION);
        formTitleLabel.setForeground(UiTheme.TEXT);

        JButton btnBack = UiTheme.outlineButton("← Ver horarios configurados");
        btnBack.addActionListener(e -> {
            setEditMode(null);
            schedulesCards.show(schedulesCardPanel, VIEW_LIST);
        });

        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);
        titleRow.add(formTitleLabel, BorderLayout.WEST);
        titleRow.add(btnBack, BorderLayout.EAST);

        JPanel presets = new JPanel(new GridLayout(1, 3, 8, 0));
        presets.setOpaque(false);
        JButton pCont = UiTheme.outlineButton("Oficina");
        pCont.addActionListener(e -> applyPreset(ScheduleType.CONTINUOUS));
        JButton pSplit = UiTheme.outlineButton("Rest. Partido");
        pSplit.addActionListener(e -> applyPreset(ScheduleType.SPLIT));
        JButton pHosp = UiTheme.outlineButton("Hospital 24h");
        pHosp.addActionListener(e -> applyPreset(ScheduleType.SHIFT_GUARD));
        presetButtons.put(ScheduleType.CONTINUOUS, pCont);
        presetButtons.put(ScheduleType.SPLIT, pSplit);
        presetButtons.put(ScheduleType.SHIFT_GUARD, pHosp);
        presets.add(pCont);
        presets.add(pSplit);
        presets.add(pHosp);

        schTypeCombo.addActionListener(e -> updatePresetHighlight((ScheduleType) schTypeCombo.getSelectedItem()));

        JPanel formTop = new JPanel(new BorderLayout(0, 10));
        formTop.setOpaque(false);
        formTop.add(titleRow, BorderLayout.NORTH);
        formTop.add(presets, BorderLayout.SOUTH);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;

        addField(fields, g, 0, 0, "Código", schCodeField);
        addField(fields, g, 1, 0, "Tipo de horario", schTypeCombo);
        g.gridwidth = 2;
        addField(fields, g, 0, 2, "Nombre descriptivo", schNameField);
        g.gridwidth = 1;
        addField(fields, g, 0, 4, "Centro de trabajo", schCenterField);
        addField(fields, g, 1, 4, "Minutos de cortesía", schGraceSpinner);
        g.gridwidth = 2;
        addField(fields, g, 0, 6, "Descripción / Reglas", schDescField);

        JPanel daysPanel = new JPanel(new WrapLayout(FlowLayout.LEFT, 6, 2));
        daysPanel.setOpaque(false);
        for (DayOfWeek day : DayOfWeek.values()) {
            JCheckBox cb = new JCheckBox(UiFormatters.dayShortLabel(day), day.getValue() <= 5);
            cb.setOpaque(false);
            dayChecks.put(day, cb);
            daysPanel.add(cb);
        }
        addField(fields, g, 0, 8, "Días laborables", daysPanel);

        JPanel slotsBox = new JPanel(new BorderLayout(0, 6));
        slotsBox.setOpaque(false);
        JPanel slotButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        slotButtons.setOpaque(false);
        JButton btnAddSlot = UiTheme.outlineButton("+ Tramo");
        btnAddSlot.addActionListener(e -> slotsModel.addRow(new Object[]{"Nuevo tramo", "08:00", "15:00", false}));
        JButton btnDelSlot = UiTheme.outlineButton("- Quitar");
        btnDelSlot.addActionListener(e -> {
            int row = slotsTable.getSelectedRow();
            if (row >= 0 && slotsModel.getRowCount() > 1) {
                slotsModel.removeRow(row);
            }
        });
        slotButtons.add(btnAddSlot);
        slotButtons.add(btnDelSlot);

        JPanel slotHeader = new JPanel(new BorderLayout(8, 0));
        slotHeader.setOpaque(false);
        slotHeader.add(UiTheme.fieldLabel("Tramos horarios / Turnos — doble clic para editar"), BorderLayout.WEST);
        slotHeader.add(slotButtons, BorderLayout.EAST);

        slotsTable.setRowHeight(30);
        slotsTable.setFont(UiTheme.FONT_BODY);
        slotsTable.getColumnModel().getColumn(1).setCellEditor(new TimeCellEditor());
        slotsTable.getColumnModel().getColumn(2).setCellEditor(new TimeCellEditor());
        JScrollPane slotsScroll = new JScrollPane(slotsTable);
        slotsScroll.setPreferredSize(new Dimension(520, 150));
        slotsBox.add(slotHeader, BorderLayout.NORTH);
        slotsBox.add(slotsScroll, BorderLayout.CENTER);

        g.gridx = 0;
        g.gridy = 10;
        g.gridwidth = 2;
        g.weighty = 1.0;
        g.fill = GridBagConstraints.BOTH;
        fields.add(slotsBox, g);

        JPanel submitRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        submitRow.setOpaque(false);
        JButton btnCancel = UiTheme.outlineButton("Cancelar");
        btnCancel.addActionListener(e -> {
            setEditMode(null);
            schedulesCards.show(schedulesCardPanel, VIEW_LIST);
        });
        btnSaveSchedule.addActionListener(e -> submitSchedule());
        submitRow.add(btnCancel);
        submitRow.add(btnSaveSchedule);

        formCard.add(formTop, BorderLayout.NORTH);
        formCard.add(fields, BorderLayout.CENTER);
        formCard.add(submitRow, BorderLayout.SOUTH);
        return formCard;
    }

    // ==================== TAB 2: EMPLEADOS Y ASIGNACIONES ====================

    private JPanel buildAssignmentsTab() {
        assignmentsCardPanel.setBackground(UiTheme.BG);
        assignmentsCardPanel.setBorder(new EmptyBorder(12, 4, 4, 4));
        assignmentsCardPanel.add(UiTheme.wrapCardScroll(buildAssignmentsListView()), VIEW_LIST);
        assignmentsCardPanel.add(UiTheme.wrapCardScroll(buildAssignFormView()), VIEW_FORM);
        assignmentsCardPanel.add(UiTheme.wrapCardScroll(buildEmployeeFormView()), VIEW_EMP_FORM);
        assignmentsCards.show(assignmentsCardPanel, VIEW_LIST);
        return assignmentsCardPanel;
    }

    private JPanel buildAssignmentsListView() {
        JPanel card = UiTheme.createCard(
                "Asignaciones activas registradas",
                "Asigna un horario a una persona por periodo o registra nuevos empleados de prueba"
        );
        JPanel actions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);

        JButton btnNewAssign = UiTheme.primaryButton("+ Asignar horario", UiTheme.ACCENT_HORARIOS);
        btnNewAssign.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_FORM));

        JButton btnNewEmp = UiTheme.outlineButton("+ Alta de empleado de prueba");
        btnNewEmp.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_EMP_FORM));

        actions.add(btnNewAssign);
        actions.add(btnNewEmp);

        UiTheme.styleTable(assignmentsTable);
        UiTheme.configureColumnWidths(assignmentsTable, 115, 220, 220, 100, 100, 240);

        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(UiTheme.wrapTableFullHeight(assignmentsTable), BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildAssignFormView() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(UiTheme.SURFACE);
        card.setBorder(UiTheme.cardBorder(16));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel("Asignar horario a persona por periodo");
        title.setFont(UiTheme.FONT_SECTION);
        JButton back = UiTheme.outlineButton("← Ver asignaciones");
        back.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_LIST));
        top.add(title, BorderLayout.WEST);
        top.add(back, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;
        g.gridwidth = 2;
        addField(grid, g, 0, 0, "Empleado", asnEmployeeCombo);
        addField(grid, g, 0, 2, "Horario", asnScheduleCombo);
        g.gridwidth = 1;
        addField(grid, g, 0, 4, "Fecha inicio", asnStartPicker);
        addField(grid, g, 1, 4, "Fecha fin", asnEndPicker);
        g.gridwidth = 2;
        addField(grid, g, 0, 6, "Observaciones", asnNotesField);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnCancel = UiTheme.outlineButton("Cancelar");
        btnCancel.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_LIST));
        JButton btnAssign = UiTheme.primaryButton("Guardar asignación", UiTheme.ACCENT_HORARIOS);
        btnAssign.addActionListener(e -> submitAssignment());
        footer.add(btnCancel);
        footer.add(btnAssign);

        card.add(top, BorderLayout.NORTH);
        card.add(grid, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildEmployeeFormView() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(UiTheme.SURFACE);
        card.setBorder(UiTheme.cardBorder(16));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel("Alta de empleado de prueba");
        title.setFont(UiTheme.FONT_SECTION);
        JButton back = UiTheme.outlineButton("← Ver asignaciones");
        back.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_LIST));
        top.add(title, BorderLayout.WEST);
        top.add(back, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;
        addField(grid, g, 0, 0, "Código", empCodeField);
        addField(grid, g, 1, 0, "Centro de trabajo", empCenterCombo);
        g.gridwidth = 2;
        addField(grid, g, 0, 2, "Nombre ficticio", empNameField);
        g.gridwidth = 1;
        addField(grid, g, 0, 4, "Departamento", empDeptField);
        addField(grid, g, 1, 4, "Rol / Puesto", empRoleField);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnCancel = UiTheme.outlineButton("Cancelar");
        btnCancel.addActionListener(e -> assignmentsCards.show(assignmentsCardPanel, VIEW_LIST));
        JButton btnCreateEmp = UiTheme.primaryButton("Registrar empleado", UiTheme.ACCENT_HORARIOS);
        btnCreateEmp.addActionListener(e -> submitEmployee());
        footer.add(btnCancel);
        footer.add(btnCreateEmp);

        card.add(top, BorderLayout.NORTH);
        card.add(grid, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    // ==================== TAB 3: GUARDIAS Y EXCEPCIONES ====================

    private JPanel buildExceptionsTab() {
        exceptionsCardPanel.setBackground(UiTheme.BG);
        exceptionsCardPanel.setBorder(new EmptyBorder(12, 4, 4, 4));
        exceptionsCardPanel.add(UiTheme.wrapCardScroll(buildExceptionsListView()), VIEW_LIST);
        exceptionsCardPanel.add(UiTheme.wrapCardScroll(buildExceptionFormView()), VIEW_FORM);
        exceptionsCards.show(exceptionsCardPanel, VIEW_LIST);
        return exceptionsCardPanel;
    }

    private JPanel buildExceptionsListView() {
        JPanel listCard = UiTheme.createCard(
                "Turnos especiales, guardias y excepciones activas",
                "Gestiona guardias 24h, turnos nocturnos, permisos y descansos post-guardia"
        );
        JPanel actions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);

        JButton btnNew = UiTheme.primaryButton("+ Programar guardia / excepción", UiTheme.ACCENT_HORARIOS);
        btnNew.addActionListener(e -> exceptionsCards.show(exceptionsCardPanel, VIEW_FORM));

        JButton btnDel = UiTheme.dangerButton("Eliminar");
        btnDel.addActionListener(e -> deleteSelectedException());

        actions.add(btnNew);
        actions.add(btnDel);

        UiTheme.styleTable(exceptionsTable);
        exceptionsTable.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(exceptionsTable, 100, 210, 130, 220, 240);

        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(UiTheme.wrapTableFullHeight(exceptionsTable), BorderLayout.CENTER);
        listCard.add(inner, BorderLayout.CENTER);
        return listCard;
    }

    private JPanel buildExceptionFormView() {
        JPanel formCard = new JPanel(new BorderLayout(0, 12));
        formCard.setBackground(UiTheme.SURFACE);
        formCard.setBorder(UiTheme.cardBorder(16));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel("Programar guardia, turno o excepción");
        title.setFont(UiTheme.FONT_SECTION);
        JButton back = UiTheme.outlineButton("← Ver listado");
        back.addActionListener(e -> exceptionsCards.show(exceptionsCardPanel, VIEW_LIST));
        top.add(title, BorderLayout.WEST);
        top.add(back, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;
        g.gridwidth = 2;
        addField(grid, g, 0, 0, "Empleado", excEmployeeCombo);
        g.gridwidth = 1;
        addField(grid, g, 0, 2, "Fecha", excDatePicker);
        addField(grid, g, 1, 2, "Tipo", excTypeCombo);
        g.gridwidth = 2;
        addField(grid, g, 0, 4, "Etiqueta del tramo", excSlotLabelField);
        g.gridwidth = 1;
        addField(grid, g, 0, 6, "Hora inicio", excSlotStartPicker);
        addField(grid, g, 1, 6, "Hora fin", excSlotEndPicker);
        g.gridwidth = 2;
        excMidnightCheck.setOpaque(false);
        g.gridx = 0;
        g.gridy = 8;
        grid.add(excMidnightCheck, g);
        addField(grid, g, 0, 9, "Motivo / Referencia", excReasonField);

        excTypeCombo.addActionListener(e -> {
            ShiftExceptionType t = (ShiftExceptionType) excTypeCombo.getSelectedItem();
            boolean needsSlot = t == ShiftExceptionType.GUARD_DUTY || t == ShiftExceptionType.SHIFT_OVERRIDE;
            excSlotLabelField.setEnabled(needsSlot);
            excSlotStartPicker.setEnabled(needsSlot);
            excSlotEndPicker.setEnabled(needsSlot);
            excMidnightCheck.setEnabled(needsSlot);
        });

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnCancel = UiTheme.outlineButton("Cancelar");
        btnCancel.addActionListener(e -> exceptionsCards.show(exceptionsCardPanel, VIEW_LIST));
        JButton btnSave = UiTheme.primaryButton("Guardar guardia / excepción", UiTheme.ACCENT_HORARIOS);
        btnSave.addActionListener(e -> submitException());
        footer.add(btnCancel);
        footer.add(btnSave);

        formCard.add(top, BorderLayout.NORTH);
        formCard.add(grid, BorderLayout.CENTER);
        formCard.add(footer, BorderLayout.SOUTH);
        return formCard;
    }

    // ==================== TAB 4: FESTIVOS ====================

    private JPanel buildHolidaysTab() {
        holidaysCardPanel.setBackground(UiTheme.BG);
        holidaysCardPanel.setBorder(new EmptyBorder(12, 4, 4, 4));
        holidaysCardPanel.add(UiTheme.wrapCardScroll(buildHolidaysListView()), VIEW_LIST);
        holidaysCardPanel.add(UiTheme.wrapCardScroll(buildHolidayFormView()), VIEW_FORM);
        holidaysCards.show(holidaysCardPanel, VIEW_LIST);
        return holidaysCardPanel;
    }

    private JPanel buildHolidaysListView() {
        JPanel listCard = UiTheme.createCard(
                "Calendario de festivos registrados",
                "Idea propia: festivos globales o específicos por centro de trabajo"
        );
        JPanel actions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        actions.setOpaque(false);

        JButton btnNew = UiTheme.primaryButton("+ Añadir festivo", UiTheme.ACCENT_HORARIOS);
        btnNew.addActionListener(e -> holidaysCards.show(holidaysCardPanel, VIEW_FORM));

        JButton btnDel = UiTheme.dangerButton("Eliminar");
        btnDel.addActionListener(e -> deleteSelectedHoliday());

        actions.add(btnNew);
        actions.add(btnDel);

        UiTheme.styleTable(holidaysTable);
        UiTheme.configureColumnWidths(holidaysTable, 110, 260, 200);

        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(UiTheme.wrapTableFullHeight(holidaysTable), BorderLayout.CENTER);
        listCard.add(inner, BorderLayout.CENTER);
        return listCard;
    }

    private JPanel buildHolidayFormView() {
        JPanel formCard = new JPanel(new BorderLayout(0, 12));
        formCard.setBackground(UiTheme.SURFACE);
        formCard.setBorder(UiTheme.cardBorder(16));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel("Añadir festivo al calendario");
        title.setFont(UiTheme.FONT_SECTION);
        JButton back = UiTheme.outlineButton("← Ver festivos");
        back.addActionListener(e -> holidaysCards.show(holidaysCardPanel, VIEW_LIST));
        top.add(title, BorderLayout.WEST);
        top.add(back, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(6, 4, 6, 4);
        g.weightx = 1.0;
        addField(grid, g, 0, 0, "Fecha", holDatePicker);
        addField(grid, g, 0, 2, "Nombre del festivo", holNameField);
        addField(grid, g, 0, 4, "Ámbito / Centro", holCenterCombo);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnCancel = UiTheme.outlineButton("Cancelar");
        btnCancel.addActionListener(e -> holidaysCards.show(holidaysCardPanel, VIEW_LIST));
        JButton btnSave = UiTheme.primaryButton("Guardar festivo", UiTheme.ACCENT_HORARIOS);
        btnSave.addActionListener(e -> submitHoliday());
        footer.add(btnCancel);
        footer.add(btnSave);

        JPanel centerWrap = new JPanel(new BorderLayout());
        centerWrap.setOpaque(false);
        centerWrap.add(grid, BorderLayout.NORTH);
        formCard.add(top, BorderLayout.NORTH);
        formCard.add(centerWrap, BorderLayout.CENTER);
        formCard.add(footer, BorderLayout.SOUTH);
        return formCard;
    }

    // ==================== HELPERS Y LÓGICA ====================

    public void showScheduleFormView() {
        schedulesCards.show(schedulesCardPanel, VIEW_FORM);
    }

    public void showScheduleListView() {
        schedulesCards.show(schedulesCardPanel, VIEW_LIST);
    }

    private void addField(JPanel panel, GridBagConstraints base, int col, int row, String label, JComponent comp) {
        GridBagConstraints lc = (GridBagConstraints) base.clone();
        lc.gridx = col;
        lc.gridy = row;
        lc.insets = new Insets(6, 4, 1, 4);
        panel.add(UiTheme.fieldLabel(label), lc);

        GridBagConstraints fc = (GridBagConstraints) base.clone();
        fc.gridx = col;
        fc.gridy = row + 1;
        fc.insets = new Insets(0, 4, 6, 4);
        panel.add(comp, fc);
    }

    private void applyPreset(ScheduleType type) {
        slotsModel.setRowCount(0);
        if (type == ScheduleType.CONTINUOUS) {
            schCodeField.setText("HOR-OFI-VERANO");
            schTypeCombo.setSelectedItem(ScheduleType.CONTINUOUS);
            schNameField.setText("Oficina - Jornada Intensiva");
            schCenterField.setText("OFICINA_CENTRAL");
            schGraceSpinner.setValue(10);
            schDescField.setText("Horario corrido de oficina L-V de 08:00 a 15:00.");
            dayChecks.forEach((d, cb) -> cb.setSelected(d.getValue() <= 5));
            slotsModel.addRow(new Object[]{"Jornada continua", "08:00", "15:00", false});
        } else if (type == ScheduleType.SPLIT) {
            schCodeField.setText("HOR-TIENDA-01");
            schTypeCombo.setSelectedItem(ScheduleType.SPLIT);
            schNameField.setText("Tienda / Restaurante - Horario Partido");
            schCenterField.setText("RESTAURANTE_ATLANTICO");
            schGraceSpinner.setValue(10);
            schDescField.setText("Dos bloques diarios con pausa intermedia no computable.");
            dayChecks.forEach((d, cb) -> cb.setSelected(d != DayOfWeek.MONDAY));
            slotsModel.addRow(new Object[]{"Turno mañana", "10:00", "14:00", false});
            slotsModel.addRow(new Object[]{"Turno tarde", "17:00", "21:00", false});
        } else {
            schCodeField.setText("HOR-HOS-GUARDIA");
            schTypeCombo.setSelectedItem(ScheduleType.SHIFT_GUARD);
            schNameField.setText("Hospital - Turnos y Guardias 24h");
            schCenterField.setText("HOSPITAL_INSULAR");
            schGraceSpinner.setValue(10);
            schDescField.setText("Cobertura continua con turnos diurnos, nocturnos (+1d) y guardias 24h.");
            dayChecks.forEach((d, cb) -> cb.setSelected(true));
            slotsModel.addRow(new Object[]{"Turno Mañana", "08:00", "15:00", false});
            slotsModel.addRow(new Object[]{"Turno Tarde", "15:00", "22:00", false});
            slotsModel.addRow(new Object[]{"Turno Noche", "22:00", "08:00", true});
            slotsModel.addRow(new Object[]{"Guardia 24h", "08:00", "08:00", true});
        }
        updatePresetHighlight(type);
    }

    private void updatePresetHighlight(ScheduleType activeType) {
        for (Map.Entry<ScheduleType, JButton> entry : presetButtons.entrySet()) {
            ScheduleType type = entry.getKey();
            JButton btn = entry.getValue();
            if (type == activeType) {
                Color activeColor = switch (type) {
                    case CONTINUOUS -> UiTheme.ACCENT_FICHAJE;
                    case SPLIT -> UiTheme.ACCENT_HORARIOS;
                    case SHIFT_GUARD -> UiTheme.PURPLE;
                };
                btn.setBackground(activeColor);
                btn.setForeground(Color.WHITE);
            } else {
                btn.setBackground(UiTheme.SURFACE);
                btn.setForeground(UiTheme.TEXT);
            }
        }
    }

    private void setEditMode(Schedule schedule) {
        if (schedule == null) {
            editingScheduleId = null;
            formTitleLabel.setText("Definir nuevo horario");
            btnSaveSchedule.setText("Guardar horario");
            return;
        }
        editingScheduleId = schedule.id();
        formTitleLabel.setText("Editar horario · " + schedule.code());
        btnSaveSchedule.setText("Guardar cambios");

        schCodeField.setText(schedule.code());
        schTypeCombo.setSelectedItem(schedule.type());
        updatePresetHighlight(schedule.type());
        schNameField.setText(schedule.name());
        schCenterField.setText(schedule.workCenter());
        schGraceSpinner.setValue(schedule.graceMinutes());
        schDescField.setText(schedule.description());
        dayChecks.forEach((d, cb) -> cb.setSelected(schedule.workingDays().contains(d)));

        slotsModel.setRowCount(0);
        for (TimeSlot slot : schedule.slots()) {
            slotsModel.addRow(new Object[]{
                    slot.label(),
                    slot.startTime().format(UiFormatters.TIME_FMT),
                    slot.endTime().format(UiFormatters.TIME_FMT),
                    slot.crossesMidnight()
            });
        }
    }

    private void submitSchedule() {
        if (slotsTable.isEditing()) {
            slotsTable.getCellEditor().stopCellEditing();
        }
        List<String> workingDays = dayChecks.entrySet().stream()
                .filter(e -> e.getValue().isSelected())
                .map(e -> e.getKey().name())
                .toList();

        List<TimeSlotPayload> slots = new ArrayList<>();
        for (int i = 0; i < slotsModel.getRowCount(); i++) {
            String label = String.valueOf(slotsModel.getValueAt(i, 0)).trim();
            String start = String.valueOf(slotsModel.getValueAt(i, 1)).trim();
            String end = String.valueOf(slotsModel.getValueAt(i, 2)).trim();
            boolean cross = Boolean.TRUE.equals(slotsModel.getValueAt(i, 3));
            slots.add(new TimeSlotPayload(label, start, end, cross));
        }

        ScheduleType type = (ScheduleType) schTypeCombo.getSelectedItem();
        SaveSchedulePayload payload = new SaveSchedulePayload(
                schCodeField.getText().trim(),
                schNameField.getText().trim(),
                schDescField.getText().trim(),
                type != null ? type.name() : ScheduleType.CONTINUOUS.name(),
                schCenterField.getText().trim(),
                workingDays,
                slots,
                (Integer) schGraceSpinner.getValue(),
                "admin-horarios"
        );

        String targetEditId = editingScheduleId;
        commandBus.execute(() -> {
            Schedule saved = targetEditId != null
                    ? gateway.updateSchedule(targetEditId, payload)
                    : gateway.createSchedule(payload);
            SwingUtilities.invokeLater(() -> {
                setEditMode(null);
                schedulesCards.show(schedulesCardPanel, VIEW_LIST);
                if (targetEditId != null) {
                    feedbackBanner.showSuccess("Horario actualizado.", saved.code() + " · " + saved.name());
                } else {
                    feedbackBanner.showSuccess("Horario creado.", saved.code() + " · " + saved.name());
                }
                refreshAllAsync();
            });
        });
    }

    private void editSelectedSchedule() {
        int viewRow = schedulesTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona un horario de la tabla para editarlo.");
            return;
        }
        Schedule sel = schedules.get(schedulesTable.convertRowIndexToModel(viewRow));
        commandBus.executeAsync(
                () -> gateway.getSchedule(sel.id()),
                fresh -> {
                    setEditMode(fresh);
                    schedulesCards.show(schedulesCardPanel, VIEW_FORM);
                    feedbackBanner.showInfo("Editando horario:", fresh.code() + " · " + fresh.name());
                }
        );
    }

    private void deleteSelectedSchedule() {
        int viewRow = schedulesTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona un horario de la tabla para eliminarlo.");
            return;
        }
        Schedule sel = schedules.get(schedulesTable.convertRowIndexToModel(viewRow));
        int confirm = JOptionPane.showConfirmDialog(
                SwingUtilities.getWindowAncestor(contentPanel),
                "¿Eliminar el horario \"" + sel.code() + " · " + sel.name() + "\"?\nSe eliminarán también sus asignaciones vinculadas.",
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) return;

        commandBus.execute(() -> {
            gateway.deleteSchedule(sel.id(), "admin-horarios");
            SwingUtilities.invokeLater(() -> {
                if (sel.id().equals(editingScheduleId)) {
                    setEditMode(null);
                }
                feedbackBanner.showSuccess("Horario eliminado.", sel.code() + " · " + sel.name());
                refreshAllAsync();
            });
        });
    }

    private void submitAssignment() {
        EmployeeItem emp = (EmployeeItem) asnEmployeeCombo.getSelectedItem();
        ScheduleItem sch = (ScheduleItem) asnScheduleCombo.getSelectedItem();
        if (emp == null || sch == null) return;
        AssignSchedulePayload payload = new AssignSchedulePayload(
                emp.employee().id(),
                sch.schedule().id(),
                asnStartPicker.getIsoString(),
                asnEndPicker.getIsoString(),
                asnNotesField.getText().trim(),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            ScheduleAssignment saved = gateway.assignSchedule(payload);
            SwingUtilities.invokeLater(() -> {
                asnNotesField.setText("");
                assignmentsCards.show(assignmentsCardPanel, VIEW_LIST);
                feedbackBanner.showSuccess("Horario asignado.", saved.id() + " (" + saved.startDate() + " a " + saved.endDate() + ")");
                refreshAllAsync();
            });
        });
    }

    private void submitEmployee() {
        CreateEmployeePayload payload = new CreateEmployeePayload(
                empCodeField.getText().trim(),
                empNameField.getText().trim(),
                empDeptField.getText().trim(),
                String.valueOf(empCenterCombo.getSelectedItem()),
                empRoleField.getText().trim(),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            Employee saved = gateway.createEmployee(payload);
            SwingUtilities.invokeLater(() -> {
                empCodeField.setText("");
                empNameField.setText("");
                empDeptField.setText("");
                empRoleField.setText("");
                assignmentsCards.show(assignmentsCardPanel, VIEW_LIST);
                feedbackBanner.showSuccess("Empleado registrado.", saved.code() + " · " + saved.fullName());
                refreshAllAsync();
            });
        });
    }

    private void submitException() {
        EmployeeItem emp = (EmployeeItem) excEmployeeCombo.getSelectedItem();
        ShiftExceptionType type = (ShiftExceptionType) excTypeCombo.getSelectedItem();
        if (emp == null || type == null) return;

        boolean needsSlot = type == ShiftExceptionType.GUARD_DUTY || type == ShiftExceptionType.SHIFT_OVERRIDE;
        TimeSlotPayload slot = needsSlot
                ? new TimeSlotPayload(
                excSlotLabelField.getText().trim(),
                excSlotStartPicker.getFormatted(),
                excSlotEndPicker.getFormatted(),
                excMidnightCheck.isSelected())
                : null;

        ShiftExceptionPayload payload = new ShiftExceptionPayload(
                emp.employee().id(),
                excDatePicker.getIsoString(),
                type.name(),
                slot,
                excReasonField.getText().trim(),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            ShiftException saved = gateway.registerShiftException(payload);
            SwingUtilities.invokeLater(() -> {
                excReasonField.setText("");
                exceptionsCards.show(exceptionsCardPanel, VIEW_LIST);
                feedbackBanner.showSuccess("Guardia / excepción registrada.",
                        UiFormatters.exceptionTypeLabel(saved.type()) + " para el " + saved.date());
                refreshAllAsync();
            });
        });
    }

    private void deleteSelectedException() {
        int viewRow = exceptionsTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona una excepción en la tabla para eliminarla.");
            return;
        }
        ShiftException sel = shiftExceptions.get(exceptionsTable.convertRowIndexToModel(viewRow));
        commandBus.execute(() -> {
            gateway.deleteShiftException(sel.id(), "admin-horarios");
            SwingUtilities.invokeLater(() -> {
                feedbackBanner.showSuccess("Excepción eliminada.", sel.id());
                refreshAllAsync();
            });
        });
    }

    private void submitHoliday() {
        CreateHolidayPayload payload = new CreateHolidayPayload(
                holDatePicker.getIsoString(),
                holNameField.getText().trim(),
                String.valueOf(holCenterCombo.getSelectedItem()),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            Holiday saved = gateway.createHoliday(payload);
            SwingUtilities.invokeLater(() -> {
                holNameField.setText("");
                holidaysCards.show(holidaysCardPanel, VIEW_LIST);
                feedbackBanner.showSuccess("Festivo añadido.", saved.name() + " (" + saved.date() + ")");
                refreshAllAsync();
            });
        });
    }

    private void deleteSelectedHoliday() {
        int viewRow = holidaysTable.getSelectedRow();
        if (viewRow < 0) {
            feedbackBanner.showInfo("Selección requerida:", "Selecciona un festivo en la tabla para eliminarlo.");
            return;
        }
        Holiday sel = holidays.get(holidaysTable.convertRowIndexToModel(viewRow));
        commandBus.execute(() -> {
            gateway.deleteHoliday(sel.id(), "admin-horarios");
            SwingUtilities.invokeLater(() -> {
                feedbackBanner.showSuccess("Festivo eliminado.", sel.name());
                refreshAllAsync();
            });
        });
    }

    public void refreshAllAsync() {
        commandBus.executeAsync(() -> new AllData(
                gateway.checkHealth(),
                gateway.listEmployees(),
                gateway.listSchedules(),
                gateway.listAssignments(null),
                gateway.listShiftExceptions(null),
                gateway.listHolidays()
        ), this::applyAllData);
    }

    public void refreshSilentlyAsync() {
        if (editingScheduleId != null) {
            return;
        }
        new SwingWorker<AllData, Void>() {
            @Override
            protected AllData doInBackground() {
                return new AllData(
                        gateway.checkHealth(),
                        gateway.listEmployees(),
                        gateway.listSchedules(),
                        gateway.listAssignments(null),
                        gateway.listShiftExceptions(null),
                        gateway.listHolidays()
                );
            }

            @Override
            protected void done() {
                try {
                    applyAllData(get());
                } catch (Exception ignored) {
                    offlineCallback.run();
                }
            }
        }.execute();
    }

    @Override
    public void dispose() {
        if (autoSyncTimer != null) {
            autoSyncTimer.stop();
        }
        super.dispose();
    }

    public void loadInitialDataSync() {
        AllData data = new AllData(
                gateway.checkHealth(),
                gateway.listEmployees(),
                gateway.listSchedules(),
                gateway.listAssignments(null),
                gateway.listShiftExceptions(null),
                gateway.listHolidays()
        );
        applyAllData(data);
    }

    private void applyAllData(AllData data) {
        onlineCallback.accept(data.health());
        employees = data.employees();
        schedules = data.schedules();
        shiftExceptions = data.exceptions();
        holidays = data.holidays();
        employeeMap = new HashMap<>();
        scheduleMap = new HashMap<>();

        Object prevAsnEmp = asnEmployeeCombo.getSelectedItem();
        String prevAsnEmpId = prevAsnEmp instanceof EmployeeItem ei ? ei.employee().id() : null;
        Object prevExcEmp = excEmployeeCombo.getSelectedItem();
        String prevExcEmpId = prevExcEmp instanceof EmployeeItem ei ? ei.employee().id() : null;
        Object prevAsnSch = asnScheduleCombo.getSelectedItem();
        String prevAsnSchId = prevAsnSch instanceof ScheduleItem si ? si.schedule().id() : null;

        DefaultComboBoxModel<EmployeeItem> empModel1 = new DefaultComboBoxModel<>();
        DefaultComboBoxModel<EmployeeItem> empModel2 = new DefaultComboBoxModel<>();
        EmployeeItem selAsnEmp = null;
        EmployeeItem selExcEmp = null;
        for (Employee e : employees) {
            employeeMap.put(e.id(), e);
            EmployeeItem item1 = new EmployeeItem(e);
            EmployeeItem item2 = new EmployeeItem(e);
            empModel1.addElement(item1);
            empModel2.addElement(item2);
            if (e.id().equals(prevAsnEmpId)) selAsnEmp = item1;
            if (e.id().equals(prevExcEmpId)) selExcEmp = item2;
        }
        asnEmployeeCombo.setModel(empModel1);
        if (selAsnEmp != null) asnEmployeeCombo.setSelectedItem(selAsnEmp);
        excEmployeeCombo.setModel(empModel2);
        if (selExcEmp != null) excEmployeeCombo.setSelectedItem(selExcEmp);

        DefaultComboBoxModel<ScheduleItem> schModel = new DefaultComboBoxModel<>();
        ScheduleItem selAsnSch = null;
        schedulesTableModel.setRowCount(0);
        for (Schedule s : schedules) {
            scheduleMap.put(s.id(), s);
            ScheduleItem sItem = new ScheduleItem(s);
            schModel.addElement(sItem);
            if (s.id().equals(prevAsnSchId)) selAsnSch = sItem;
            schedulesTableModel.addRow(new Object[]{
                    s.code(),
                    s.name(),
                    UiFormatters.scheduleTypeLabel(s.type()),
                    UiFormatters.workCenterLabel(s.workCenter()),
                    UiFormatters.formatDays(s.workingDays()),
                    s.graceMinutes() + " min",
                    UiFormatters.formatSlots(s.slots())
            });
        }
        asnScheduleCombo.setModel(schModel);
        if (selAsnSch != null) asnScheduleCombo.setSelectedItem(selAsnSch);

        assignmentsModel.setRowCount(0);
        for (ScheduleAssignment a : data.assignments()) {
            Employee e = employeeMap.get(a.employeeId());
            Schedule s = scheduleMap.get(a.scheduleId());
            assignmentsModel.addRow(new Object[]{
                    a.id(),
                    e != null ? e.code() + " · " + e.fullName() : a.employeeId(),
                    s != null ? s.name() : a.scheduleId(),
                    a.startDate().toString(),
                    a.endDate().toString(),
                    a.notes() != null && !a.notes().isBlank() ? a.notes() : "-"
            });
        }

        exceptionsModel.setRowCount(0);
        for (ShiftException ex : shiftExceptions) {
            Employee e = employeeMap.get(ex.employeeId());
            exceptionsModel.addRow(new Object[]{
                    ex.date().toString(),
                    e != null ? e.code() + " · " + e.fullName() : ex.employeeId(),
                    UiFormatters.exceptionTypeLabel(ex.type()),
                    ex.customSlot() != null ? UiFormatters.formatSlots(List.of(ex.customSlot())) : "Sin tramo (descanso/permiso)",
                    ex.reason()
            });
        }

        holidaysModel.setRowCount(0);
        for (Holiday h : holidays) {
            holidaysModel.addRow(new Object[]{h.date().toString(), h.name(), UiFormatters.workCenterLabel(h.workCenter())});
        }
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
            return employee.code() + " · " + employee.fullName() + " · " + UiFormatters.workCenterLabel(employee.workCenter());
        }
    }

    private record ScheduleItem(Schedule schedule) {
        @Override
        public String toString() {
            return schedule.code() + " · " + schedule.name();
        }
    }

    private record AllData(
            HealthStatus health,
            List<Employee> employees,
            List<Schedule> schedules,
            List<ScheduleAssignment> assignments,
            List<ShiftException> exceptions,
            List<Holiday> holidays
    ) {
    }
}
