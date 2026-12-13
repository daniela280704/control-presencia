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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.List;

public class HorariosFrame extends JFrame {

    private final PresenceGateway gateway;
    private final CommandBus commandBus;

    private final AppHeaderPanel headerPanel;
    private final FeedbackBanner feedbackBanner = new FeedbackBanner();
    private final JTabbedPane tabs = new JTabbedPane();

    private List<Employee> employees = List.of();
    private List<Schedule> schedules = List.of();
    private List<ShiftException> shiftExceptions = List.of();
    private List<Holiday> holidays = List.of();
    private Map<String, Employee> employeeMap = new HashMap<>();
    private Map<String, Schedule> scheduleMap = new HashMap<>();
    private String editingScheduleId = null;

    // Tab 1: Horarios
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
            new Object[]{"Etiqueta", "Inicio (HH:mm)", "Fin (HH:mm)", "+1d"}, 0
    ) {
        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return columnIndex == 3 ? Boolean.class : String.class;
        }
    };
    private final JTable slotsTable = new JTable(slotsModel);
    private final JButton btnSaveSchedule = UiTheme.primaryButton("Guardar horario", UiTheme.ACCENT_HORARIOS);
    private final JButton btnCancelEdit = UiTheme.outlineButton("Cancelar edición");

    private final DefaultTableModel schedulesTableModel = readOnlyModel(
            "Código", "Nombre", "Tipo", "Centro", "Días", "Cortesía", "Tramos horarios");
    private final JTable schedulesTable = new ResponsiveTable(schedulesTableModel);

    // Tab 2: Empleados y Asignaciones
    private final JComboBox<EmployeeItem> asnEmployeeCombo = new JComboBox<>();
    private final JComboBox<ScheduleItem> asnScheduleCombo = new JComboBox<>();
    private final JTextField asnStartField = new JTextField(LocalDate.now().toString());
    private final JTextField asnEndField = new JTextField(LocalDate.now().plusDays(180).toString());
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

    // Tab 3: Guardias y excepciones
    private final JComboBox<EmployeeItem> excEmployeeCombo = new JComboBox<>();
    private final JTextField excDateField = new JTextField(LocalDate.now().toString());
    private final JComboBox<ShiftExceptionType> excTypeCombo = new JComboBox<>(ShiftExceptionType.values());
    private final JTextField excSlotLabelField = new JTextField("Guardia 24h Urgencias");
    private final JTextField excSlotStartField = new JTextField("08:00");
    private final JTextField excSlotEndField = new JTextField("08:00");
    private final JCheckBox excMidnightCheck = new JCheckBox("Cruza medianoche (+1 día)", true);
    private final JTextField excReasonField = new JTextField();
    private final DefaultTableModel exceptionsModel = readOnlyModel(
            "Fecha", "Empleado", "Tipo", "Tramo específico", "Motivo");
    private final JTable exceptionsTable = new ResponsiveTable(exceptionsModel);

    // Tab 4: Festivos
    private final JTextField holDateField = new JTextField(LocalDate.now().plusDays(14).toString());
    private final JTextField holNameField = new JTextField();
    private final JComboBox<String> holCenterCombo = new JComboBox<>(
            new String[]{"ALL", "OFICINA_CENTRAL", "RESTAURANTE_ATLANTICO", "HOSPITAL_INSULAR"});
    private final DefaultTableModel holidaysModel = readOnlyModel("Fecha", "Festivo", "Centro / Ámbito");
    private final JTable holidaysTable = new ResponsiveTable(holidaysModel);

    public HorariosFrame(PresenceGateway gateway) {
        super("App 3 · Definición de Horarios, Turnos y Guardias — Control de Presencia");
        this.gateway = gateway;
        this.commandBus = new CommandBus(feedbackBanner::showError);

        this.headerPanel = new AppHeaderPanel(
                "HG",
                "Administración de Horarios, Turnos y Guardias",
                "App 3 (Swing) · Horario corrido, partido, turnos rotatorios, guardias y festivos",
                gateway.baseUrl(),
                UiTheme.ACCENT_HORARIOS,
                this::refreshAllAsync
        );

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        UiTheme.applyResponsiveWindowBounds(this, 1340, 830, 880, 650);

        buildLayout();
        applyPreset(ScheduleType.CONTINUOUS);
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
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.addTab("Horarios y Reglas", buildSchedulesTab());
        tabs.addTab("Empleados y Asignaciones", buildAssignmentsTab());
        tabs.addTab("Turnos, Guardias y Excepciones", buildExceptionsTab());
        tabs.addTab("Calendario de Festivos", buildHolidaysTab());

        content.add(tabs, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildSchedulesTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(12, 4, 4, 4));

        // Izquierda: formulario de creación/edición
        JPanel formCard = new JPanel(new BorderLayout(0, 10));
        formCard.setBackground(UiTheme.SURFACE);
        formCard.setBorder(UiTheme.cardBorder(14));
        formCard.setPreferredSize(new Dimension(410, 610));
        formCard.setMinimumSize(new Dimension(340, 520));

        formTitleLabel.setFont(UiTheme.FONT_SECTION);
        formTitleLabel.setForeground(UiTheme.TEXT);

        JPanel presets = new JPanel(new GridLayout(1, 3, 6, 0));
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

        JPanel formTop = new JPanel(new BorderLayout(0, 8));
        formTop.setOpaque(false);
        formTop.add(formTitleLabel, BorderLayout.NORTH);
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
        addField(fields, g, 1, 4, "Cortesía retraso (min)", schGraceSpinner);
        g.gridwidth = 2;
        addField(fields, g, 0, 6, "Descripción / Reglas", schDescField);

        // Días laborables
        JPanel daysPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        daysPanel.setOpaque(false);
        for (DayOfWeek day : DayOfWeek.values()) {
            JCheckBox cb = new JCheckBox(UiFormatters.dayShortLabel(day), day.getValue() <= 5);
            cb.setOpaque(false);
            dayChecks.put(day, cb);
            daysPanel.add(cb);
        }
        addField(fields, g, 0, 8, "Días laborables", daysPanel);

        // Tramos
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
        slotHeader.add(UiTheme.fieldLabel("Tramos horarios / Turnos"), BorderLayout.WEST);
        slotHeader.add(slotButtons, BorderLayout.EAST);

        slotsTable.setRowHeight(28);
        slotsTable.setFont(UiTheme.FONT_SMALL);
        JScrollPane slotsScroll = new JScrollPane(slotsTable);
        slotsScroll.setPreferredSize(new Dimension(380, 96));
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
        btnCancelEdit.setVisible(false);
        btnCancelEdit.addActionListener(e -> {
            setEditMode(null);
            applyPreset(ScheduleType.CONTINUOUS);
            feedbackBanner.showInfo("Edición cancelada.", "Formulario en modo creación.");
        });
        btnSaveSchedule.addActionListener(e -> submitSchedule());
        submitRow.add(btnCancelEdit);
        submitRow.add(btnSaveSchedule);

        formCard.add(formTop, BorderLayout.NORTH);
        formCard.add(fields, BorderLayout.CENTER);
        formCard.add(submitRow, BorderLayout.SOUTH);

        // Derecha: tabla de horarios configurados con Editar (PUT) y Eliminar (DELETE)
        JPanel listCard = UiTheme.createCard(
                "Horarios configurados",
                "Cada tipo delega su cómputo a una regla explícita en el dominio (Continuous / Split / ShiftGuard)"
        );
        JPanel listActions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        listActions.setOpaque(false);
        JButton btnEdit = UiTheme.primaryButton("Editar (GET/PUT)", UiTheme.ACCENT_HORARIOS);
        btnEdit.addActionListener(e -> editSelectedSchedule());
        JButton btnDelete = UiTheme.dangerButton("Eliminar (DELETE)");
        btnDelete.addActionListener(e -> deleteSelectedSchedule());
        listActions.add(btnEdit);
        listActions.add(btnDelete);

        UiTheme.styleTable(schedulesTable);
        schedulesTable.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(schedulesTable, 105, 200, 130, 155, 145, 75, 290);

        JPanel listInner = new JPanel(new BorderLayout(0, 10));
        listInner.setOpaque(false);
        listInner.add(listActions, BorderLayout.NORTH);
        listInner.add(new JScrollPane(schedulesTable), BorderLayout.CENTER);
        listCard.add(listInner, BorderLayout.CENTER);

        JSplitPane split = UiTheme.createHorizontalSplit(
                UiTheme.wrapCardScroll(formCard),
                listCard,
                420,
                0.35
        );
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildAssignmentsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(14, 4, 4, 4));

        JPanel topForms = new JPanel(new GridLayout(1, 2, 16, 0));
        topForms.setOpaque(false);

        // Formulario Asignación
        JPanel asnCard = UiTheme.createCard("Asignar horario a persona por periodo", "Define la vigencia [inicio, fin] sobre un empleado");
        JPanel asnGrid = new JPanel(new GridBagLayout());
        asnGrid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;
        g.gridwidth = 2;
        addField(asnGrid, g, 0, 0, "Empleado", asnEmployeeCombo);
        addField(asnGrid, g, 0, 2, "Horario", asnScheduleCombo);
        g.gridwidth = 1;
        addField(asnGrid, g, 0, 4, "Fecha inicio (YYYY-MM-DD)", asnStartField);
        addField(asnGrid, g, 1, 4, "Fecha fin (YYYY-MM-DD)", asnEndField);
        g.gridwidth = 2;
        addField(asnGrid, g, 0, 6, "Observaciones", asnNotesField);
        JButton btnAssign = UiTheme.primaryButton("Asignar horario", UiTheme.ACCENT_HORARIOS);
        btnAssign.addActionListener(e -> submitAssignment());
        asnCard.add(asnGrid, BorderLayout.CENTER);
        asnCard.add(btnAssign, BorderLayout.SOUTH);

        // Formulario Empleado
        JPanel empCard = UiTheme.createCard("Alta de empleado de prueba", "Usar únicamente identidades ficticias (Demo)");
        JPanel empGrid = new JPanel(new GridBagLayout());
        empGrid.setOpaque(false);
        GridBagConstraints g2 = new GridBagConstraints();
        g2.fill = GridBagConstraints.HORIZONTAL;
        g2.insets = new Insets(4, 4, 4, 4);
        g2.weightx = 0.5;
        addField(empGrid, g2, 0, 0, "Código", empCodeField);
        addField(empGrid, g2, 1, 0, "Centro de trabajo", empCenterCombo);
        g2.gridwidth = 2;
        addField(empGrid, g2, 0, 2, "Nombre ficticio", empNameField);
        g2.gridwidth = 1;
        addField(empGrid, g2, 0, 4, "Departamento", empDeptField);
        addField(empGrid, g2, 1, 4, "Rol / Puesto", empRoleField);
        JButton btnCreateEmp = UiTheme.primaryButton("Registrar empleado", UiTheme.ACCENT_HORARIOS);
        btnCreateEmp.addActionListener(e -> submitEmployee());
        empCard.add(empGrid, BorderLayout.CENTER);
        empCard.add(btnCreateEmp, BorderLayout.SOUTH);

        topForms.add(asnCard);
        topForms.add(empCard);

        UiTheme.styleTable(assignmentsTable);
        UiTheme.configureColumnWidths(assignmentsTable, 110, 210, 210, 95, 95, 220);
        JPanel tableCard = UiTheme.createCard("Asignaciones activas registradas", null);
        tableCard.add(new JScrollPane(assignmentsTable), BorderLayout.CENTER);

        panel.add(topForms, BorderLayout.NORTH);
        panel.add(tableCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildExceptionsTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(12, 4, 4, 4));

        JPanel formCard = UiTheme.createCard("Programar guardia, turno o excepción", "Guardias 24h, turnos nocturnos, permisos o salientes");
        formCard.setPreferredSize(new Dimension(385, 530));
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 4, 4, 4);
        g.weightx = 0.5;
        g.gridwidth = 2;
        addField(grid, g, 0, 0, "Empleado", excEmployeeCombo);
        g.gridwidth = 1;
        addField(grid, g, 0, 2, "Fecha (YYYY-MM-DD)", excDateField);
        addField(grid, g, 1, 2, "Tipo", excTypeCombo);
        g.gridwidth = 2;
        addField(grid, g, 0, 4, "Etiqueta del tramo", excSlotLabelField);
        g.gridwidth = 1;
        addField(grid, g, 0, 6, "Inicio (HH:mm)", excSlotStartField);
        addField(grid, g, 1, 6, "Fin (HH:mm)", excSlotEndField);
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
            excSlotStartField.setEnabled(needsSlot);
            excSlotEndField.setEnabled(needsSlot);
            excMidnightCheck.setEnabled(needsSlot);
        });

        JButton btnSaveExc = UiTheme.primaryButton("Registrar guardia / excepción", UiTheme.ACCENT_HORARIOS);
        btnSaveExc.addActionListener(e -> submitException());
        formCard.add(grid, BorderLayout.CENTER);
        formCard.add(btnSaveExc, BorderLayout.SOUTH);

        JPanel listCard = UiTheme.createCard("Turnos especiales, guardias y excepciones activas", null);
        JButton btnDelExc = UiTheme.dangerButton("Eliminar excepción seleccionada");
        btnDelExc.addActionListener(e -> deleteSelectedException());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        actions.add(btnDelExc);

        UiTheme.styleTable(exceptionsTable);
        exceptionsTable.getColumnModel().getColumn(2).setCellRenderer(new BadgeTableCellRenderer());
        UiTheme.configureColumnWidths(exceptionsTable, 95, 200, 125, 210, 220);
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(new JScrollPane(exceptionsTable), BorderLayout.CENTER);
        listCard.add(inner, BorderLayout.CENTER);

        panel.add(UiTheme.createHorizontalSplit(UiTheme.wrapCardScroll(formCard), listCard, 395, 0.34), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildHolidaysTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.BG);
        panel.setBorder(new EmptyBorder(12, 4, 4, 4));

        JPanel formCard = UiTheme.createCard("Añadir festivo al calendario", "Idea propia: festivos globales o por centro de trabajo");
        formCard.setPreferredSize(new Dimension(350, 380));
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(6, 4, 6, 4);
        g.weightx = 1.0;
        addField(grid, g, 0, 0, "Fecha (YYYY-MM-DD)", holDateField);
        addField(grid, g, 0, 2, "Nombre del festivo", holNameField);
        addField(grid, g, 0, 4, "Ámbito / Centro", holCenterCombo);

        JButton btnSaveHol = UiTheme.primaryButton("Añadir festivo", UiTheme.ACCENT_HORARIOS);
        btnSaveHol.addActionListener(e -> submitHoliday());
        formCard.add(grid, BorderLayout.NORTH);
        formCard.add(btnSaveHol, BorderLayout.SOUTH);

        JPanel listCard = UiTheme.createCard("Calendario de festivos registrados", null);
        JButton btnDelHol = UiTheme.dangerButton("Eliminar festivo seleccionado");
        btnDelHol.addActionListener(e -> deleteSelectedHoliday());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        actions.add(btnDelHol);

        UiTheme.styleTable(holidaysTable);
        UiTheme.configureColumnWidths(holidaysTable, 100, 240, 180);
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.add(actions, BorderLayout.NORTH);
        inner.add(new JScrollPane(holidaysTable), BorderLayout.CENTER);
        listCard.add(inner, BorderLayout.CENTER);

        panel.add(UiTheme.createHorizontalSplit(UiTheme.wrapCardScroll(formCard), listCard, 365, 0.32), BorderLayout.CENTER);
        return panel;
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
            btnCancelEdit.setVisible(false);
            return;
        }
        editingScheduleId = schedule.id();
        formTitleLabel.setText("Editar horario · " + schedule.code());
        btnSaveSchedule.setText("Actualizar horario (PUT)");
        btnCancelEdit.setVisible(true);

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
                if (targetEditId != null) {
                    setEditMode(null);
                    applyPreset(ScheduleType.CONTINUOUS);
                    feedbackBanner.showSuccess("Horario actualizado (PUT).", saved.code() + " · " + saved.name());
                } else {
                    feedbackBanner.showSuccess("Horario creado (POST).", saved.code() + " · " + saved.name());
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
                    feedbackBanner.showInfo("Modo edición activo:", "Editando " + fresh.code() + " · " + fresh.name() + " vía PUT /api/schedules/" + fresh.id());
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
                this,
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
                    applyPreset(ScheduleType.CONTINUOUS);
                }
                feedbackBanner.showSuccess("Horario eliminado (DELETE).", sel.code() + " · " + sel.name());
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
                asnStartField.getText().trim(),
                asnEndField.getText().trim(),
                asnNotesField.getText().trim(),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            ScheduleAssignment saved = gateway.assignSchedule(payload);
            SwingUtilities.invokeLater(() -> {
                asnNotesField.setText("");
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
                excSlotStartField.getText().trim(),
                excSlotEndField.getText().trim(),
                excMidnightCheck.isSelected())
                : null;

        ShiftExceptionPayload payload = new ShiftExceptionPayload(
                emp.employee().id(),
                excDateField.getText().trim(),
                type.name(),
                slot,
                excReasonField.getText().trim(),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            ShiftException saved = gateway.registerShiftException(payload);
            SwingUtilities.invokeLater(() -> {
                excReasonField.setText("");
                feedbackBanner.showSuccess("Guardia / excepción registrada.", saved.type() + " para el " + saved.date());
                refreshAllAsync();
            });
        });
    }

    private void deleteSelectedException() {
        int viewRow = exceptionsTable.getSelectedRow();
        if (viewRow < 0) return;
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
                holDateField.getText().trim(),
                holNameField.getText().trim(),
                String.valueOf(holCenterCombo.getSelectedItem()),
                "admin-horarios"
        );
        commandBus.execute(() -> {
            Holiday saved = gateway.createHoliday(payload);
            SwingUtilities.invokeLater(() -> {
                holNameField.setText("");
                feedbackBanner.showSuccess("Festivo añadido.", saved.name() + " (" + saved.date() + ")");
                refreshAllAsync();
            });
        });
    }

    private void deleteSelectedHoliday() {
        int viewRow = holidaysTable.getSelectedRow();
        if (viewRow < 0) return;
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
        headerPanel.setHealthOnline(data.health());
        employees = data.employees();
        schedules = data.schedules();
        shiftExceptions = data.exceptions();
        holidays = data.holidays();
        employeeMap = new HashMap<>();
        scheduleMap = new HashMap<>();

        DefaultComboBoxModel<EmployeeItem> empModel1 = new DefaultComboBoxModel<>();
        DefaultComboBoxModel<EmployeeItem> empModel2 = new DefaultComboBoxModel<>();
        for (Employee e : employees) {
            employeeMap.put(e.id(), e);
            empModel1.addElement(new EmployeeItem(e));
            empModel2.addElement(new EmployeeItem(e));
        }
        asnEmployeeCombo.setModel(empModel1);
        excEmployeeCombo.setModel(empModel2);

        DefaultComboBoxModel<ScheduleItem> schModel = new DefaultComboBoxModel<>();
        schedulesTableModel.setRowCount(0);
        for (Schedule s : schedules) {
            scheduleMap.put(s.id(), s);
            schModel.addElement(new ScheduleItem(s));
            schedulesTableModel.addRow(new Object[]{
                    s.code(),
                    s.name(),
                    UiFormatters.scheduleTypeLabel(s.type()),
                    s.workCenter(),
                    UiFormatters.formatDays(s.workingDays()),
                    s.graceMinutes() + " min",
                    UiFormatters.formatSlots(s.slots())
            });
        }
        asnScheduleCombo.setModel(schModel);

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
            holidaysModel.addRow(new Object[]{h.date().toString(), h.name(), h.workCenter()});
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
            return employee.code() + " · " + employee.fullName() + " (" + employee.workCenter() + ")";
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
