package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Selector visual de hora con panel emergente (cuadrícula de horas 00-23, minutos 00-55,
 * ajuste fino -1/+1 min y botón Ahora) e icono vectorial de reloj.
 */
public class TimePickerField extends JPanel {

    private static final DateTimeFormatter FMT_HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FMT_HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final boolean includeSeconds;
    private final Color accent;
    private final JTextField textField = new JTextField(5);
    private final JButton openBtn = UiTheme.outlineButton("");
    private final List<Runnable> listeners = new ArrayList<>();

    private LocalTime selectedTime;

    public TimePickerField(LocalTime initialTime, boolean includeSeconds) {
        this(initialTime, includeSeconds, UiTheme.ACCENT_HORARIOS);
    }

    public TimePickerField(LocalTime initialTime, Color accent) {
        this(initialTime, false, accent);
    }

    public TimePickerField(LocalTime initialTime, boolean includeSeconds, Color accent) {
        super(new BorderLayout(4, 0));
        this.includeSeconds = includeSeconds;
        this.accent = accent != null ? accent : UiTheme.ACCENT_FICHAJE;
        setOpaque(false);

        textField.setFont(UiTheme.FONT_MONO);
        textField.setEditable(false);
        textField.setBackground(Color.WHITE);
        textField.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        textField.setColumns(includeSeconds ? 8 : 5);

        openBtn.setIcon(new ClockIcon());
        openBtn.setToolTipText("Seleccionar hora");
        openBtn.setMargin(new Insets(4, 8, 4, 8));
        openBtn.setPreferredSize(new Dimension(34, 28));

        add(textField, BorderLayout.CENTER);
        add(openBtn, BorderLayout.EAST);

        setTime(initialTime != null ? initialTime : LocalTime.of(8, 0));

        openBtn.addActionListener(e -> showTimePopup());
        textField.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (isEnabled()) {
                    showTimePopup();
                }
            }
        });
    }

    public LocalTime getTime() {
        return selectedTime;
    }

    public String getFormatted() {
        return selectedTime.format(includeSeconds ? FMT_HMS : FMT_HM);
    }

    public void setTime(LocalTime time) {
        LocalTime target = time != null ? time : LocalTime.of(8, 0);
        this.selectedTime = includeSeconds
                ? target.withNano(0)
                : LocalTime.of(target.getHour(), target.getMinute());
        textField.setText(this.selectedTime.format(includeSeconds ? FMT_HMS : FMT_HM));
        fireChanged();
    }

    public void setTimeFromString(String raw) {
        if (raw == null || raw.isBlank()) return;
        try {
            setTime(LocalTime.parse(raw.trim()));
        } catch (Exception ignored) {
        }
    }

    public void addChangeListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        textField.setEnabled(enabled);
        openBtn.setEnabled(enabled);
        textField.setBackground(enabled ? Color.WHITE : UiTheme.SURFACE_ALT);
    }

    private void fireChanged() {
        for (Runnable r : listeners) {
            r.run();
        }
    }

    private void showTimePopup() {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(new LineBorder(UiTheme.BORDER, 1, true));
        popup.setBackground(UiTheme.SURFACE);

        JPanel wrapper = new JPanel(new BorderLayout(0, 10));
        wrapper.setBackground(UiTheme.SURFACE);
        wrapper.setBorder(new EmptyBorder(12, 12, 12, 12));

        // Cabecera: vista previa grande + ajuste fino -1 / +1 min
        JLabel previewLabel = new JLabel(selectedTime.format(FMT_HM), SwingConstants.CENTER);
        previewLabel.setFont(new Font("Consolas", Font.BOLD, 22));
        previewLabel.setForeground(accent);

        JButton minusMin = smallBtn("−1 min");
        JButton plusMin = smallBtn("+1 min");

        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.setBackground(UiTheme.SURFACE_ALT);
        topBar.setBorder(UiTheme.cardBorder(8));
        topBar.add(minusMin, BorderLayout.WEST);
        topBar.add(previewLabel, BorderLayout.CENTER);
        topBar.add(plusMin, BorderLayout.EAST);

        // Cuadrícula de horas (00..23)
        JPanel hoursGrid = new JPanel(new GridLayout(4, 6, 4, 4));
        hoursGrid.setOpaque(false);
        List<JButton> hourButtons = new ArrayList<>();

        // Cuadrícula de minutos (00, 05, ..., 55)
        JPanel minsGrid = new JPanel(new GridLayout(2, 6, 4, 4));
        minsGrid.setOpaque(false);
        List<JButton> minButtons = new ArrayList<>();

        Runnable refreshStyles = () -> {
            previewLabel.setText(selectedTime.format(FMT_HM));
            for (int h = 0; h < hourButtons.size(); h++) {
                styleCell(hourButtons.get(h), h == selectedTime.getHour());
            }
            for (int i = 0; i < minButtons.size(); i++) {
                styleCell(minButtons.get(i), i * 5 == selectedTime.getMinute());
            }
        };

        for (int h = 0; h < 24; h++) {
            final int hour = h;
            JButton btn = new JButton(String.format("%02d", hour));
            btn.setFont(UiTheme.FONT_SMALL);
            btn.setMargin(new Insets(4, 2, 4, 2));
            btn.setPreferredSize(new Dimension(44, 28));
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> {
                setTime(LocalTime.of(hour, selectedTime.getMinute()));
                refreshStyles.run();
            });
            hourButtons.add(btn);
            hoursGrid.add(btn);
        }

        for (int m = 0; m < 60; m += 5) {
            final int minute = m;
            JButton btn = new JButton(String.format("%02d", minute));
            btn.setFont(UiTheme.FONT_SMALL);
            btn.setMargin(new Insets(4, 2, 4, 2));
            btn.setPreferredSize(new Dimension(44, 28));
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> {
                setTime(LocalTime.of(selectedTime.getHour(), minute));
                refreshStyles.run();
            });
            minButtons.add(btn);
            minsGrid.add(btn);
        }

        minusMin.addActionListener(e -> {
            setTime(selectedTime.minusMinutes(1));
            refreshStyles.run();
        });
        plusMin.addActionListener(e -> {
            setTime(selectedTime.plusMinutes(1));
            refreshStyles.run();
        });

        JPanel grids = new JPanel();
        grids.setOpaque(false);
        grids.setLayout(new BoxLayout(grids, BoxLayout.Y_AXIS));

        JLabel hLbl = UiTheme.fieldLabel("Hora");
        hLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        hoursGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel mLbl = UiTheme.fieldLabel("Minutos");
        mLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        minsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        grids.add(hLbl);
        grids.add(Box.createVerticalStrut(4));
        grids.add(hoursGrid);
        grids.add(Box.createVerticalStrut(10));
        grids.add(mLbl);
        grids.add(Box.createVerticalStrut(4));
        grids.add(minsGrid);

        // Pie: Ahora + Listo
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        footer.setOpaque(false);
        JButton nowBtn = UiTheme.outlineButton("Ahora");
        nowBtn.setMargin(new Insets(3, 10, 3, 10));
        nowBtn.addActionListener(e -> {
            LocalTime now = LocalTime.now();
            setTime(LocalTime.of(now.getHour(), now.getMinute()));
            refreshStyles.run();
        });
        JButton okBtn = UiTheme.primaryButton("Aceptar", accent);
        okBtn.setMargin(new Insets(3, 12, 3, 12));
        okBtn.addActionListener(e -> popup.setVisible(false));
        footer.add(nowBtn);
        footer.add(okBtn);

        refreshStyles.run();

        wrapper.add(topBar, BorderLayout.NORTH);
        wrapper.add(grids, BorderLayout.CENTER);
        wrapper.add(footer, BorderLayout.SOUTH);

        popup.add(wrapper);
        popup.pack();
        popup.show(this, 0, getHeight() + 2);
    }

    private void styleCell(JButton btn, boolean active) {
        if (active) {
            btn.setBackground(accent);
            btn.setForeground(Color.WHITE);
            btn.setFont(UiTheme.FONT_BOLD);
        } else {
            btn.setBackground(UiTheme.SURFACE);
            btn.setForeground(UiTheme.TEXT);
            btn.setFont(UiTheme.FONT_SMALL);
        }
    }

    private static JButton smallBtn(String text) {
        JButton btn = UiTheme.outlineButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btn.setMargin(new Insets(3, 8, 3, 8));
        return btn;
    }

    /**
     * Icono vectorial de reloj dibujado con Graphics2D para nitidez en cualquier pantalla.
     */
    private static final class ClockIcon implements Icon {
        @Override
        public int getIconWidth() {
            return 14;
        }

        @Override
        public int getIconHeight() {
            return 14;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fg = c.isEnabled() ? UiTheme.TEXT : UiTheme.TEXT_MUTED;
            g2.setColor(fg);
            g2.setStroke(new BasicStroke(1.3f));
            g2.drawOval(x + 1, y + 1, 11, 11);
            g2.drawLine(x + 6, y + 6, x + 6, y + 3);
            g2.drawLine(x + 6, y + 6, x + 9, y + 7);
            g2.dispose();
        }
    }
}
