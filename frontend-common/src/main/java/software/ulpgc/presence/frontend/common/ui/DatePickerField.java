package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Selector visual de fecha con calendario mensual emergente (sin dependencias externas).
 */
public class DatePickerField extends JPanel {

    private static final Locale ES = new Locale("es", "ES");
    private static final String[] WEEKDAYS = {"L", "M", "X", "J", "V", "S", "D"};

    private final JTextField textField = new JTextField(11);
    private final JButton openBtn = UiTheme.outlineButton("");
    private final boolean optional;
    private final Color accent;
    private final List<Runnable> listeners = new ArrayList<>();

    private LocalDate selectedDate;

    public DatePickerField(LocalDate initialDate, boolean optional, Color accent) {
        super(new BorderLayout(4, 0));
        this.optional = optional;
        this.accent = accent != null ? accent : UiTheme.ACCENT_CONSULTA;
        setOpaque(false);

        textField.setFont(UiTheme.FONT_MONO);
        textField.setHorizontalAlignment(SwingConstants.CENTER);
        textField.setEditable(false);
        textField.setPreferredSize(new Dimension(108, 30));
        textField.setBackground(Color.WHITE);
        textField.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (optional) {
            textField.putClientProperty("JTextField.placeholderText", "Sin filtro");
        }

        openBtn.setIcon(new CalendarIcon());
        openBtn.setToolTipText("Seleccionar fecha en calendario");
        openBtn.setMargin(new Insets(4, 8, 4, 8));
        openBtn.setPreferredSize(new Dimension(34, 28));

        add(textField, BorderLayout.CENTER);
        add(openBtn, BorderLayout.EAST);

        setDate(initialDate);

        openBtn.addActionListener(e -> showCalendarPopup());
        textField.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (isEnabled()) {
                    showCalendarPopup();
                }
            }
        });
    }

    public LocalDate getDate() {
        return selectedDate;
    }

    public String getIsoString() {
        return selectedDate != null ? selectedDate.toString() : "";
    }

    public void setDate(LocalDate date) {
        this.selectedDate = date;
        textField.setText(date != null ? date.toString() : "");
        fireChanged();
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

    private void showCalendarPopup() {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(new LineBorder(UiTheme.BORDER, 1, true));
        popup.setBackground(UiTheme.SURFACE);

        YearMonth[] viewing = {YearMonth.from(selectedDate != null ? selectedDate : LocalDate.now())};

        JPanel wrapper = new JPanel(new BorderLayout(0, 8));
        wrapper.setBackground(UiTheme.SURFACE);
        wrapper.setBorder(new EmptyBorder(10, 10, 10, 10));
        wrapper.setPreferredSize(new Dimension(280, 275));

        JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
        monthLabel.setFont(UiTheme.FONT_BOLD);
        monthLabel.setForeground(UiTheme.TEXT);

        JButton prevYear = smallNavBtn("<<");
        JButton prevMonth = smallNavBtn("<");
        JButton nextMonth = smallNavBtn(">");
        JButton nextYear = smallNavBtn(">>");

        JPanel leftNav = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        leftNav.setOpaque(false);
        leftNav.add(prevYear);
        leftNav.add(prevMonth);

        JPanel rightNav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        rightNav.setOpaque(false);
        rightNav.add(nextMonth);
        rightNav.add(nextYear);

        JPanel header = new JPanel(new BorderLayout(4, 0));
        header.setOpaque(false);
        header.add(leftNav, BorderLayout.WEST);
        header.add(monthLabel, BorderLayout.CENTER);
        header.add(rightNav, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridLayout(7, 7, 3, 3));
        grid.setOpaque(false);

        Runnable rebuildGrid = () -> {
            YearMonth ym = viewing[0];
            String monthName = ym.getMonth().getDisplayName(TextStyle.FULL, ES);
            monthName = Character.toUpperCase(monthName.charAt(0)) + monthName.substring(1);
            monthLabel.setText(monthName + " " + ym.getYear());

            grid.removeAll();
            for (String wd : WEEKDAYS) {
                JLabel lbl = new JLabel(wd, SwingConstants.CENTER);
                lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
                lbl.setForeground(UiTheme.TEXT_MUTED);
                grid.add(lbl);
            }

            LocalDate first = ym.atDay(1);
            int offset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            for (int i = 0; i < offset; i++) {
                grid.add(new JLabel(""));
            }

            LocalDate today = LocalDate.now();
            for (int day = 1; day <= ym.lengthOfMonth(); day++) {
                LocalDate current = ym.atDay(day);
                JButton dayBtn = new JButton(String.valueOf(day));
                dayBtn.setFont(UiTheme.FONT_SMALL);
                dayBtn.setMargin(new Insets(2, 2, 2, 2));
                dayBtn.setFocusPainted(false);
                dayBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                if (current.equals(selectedDate)) {
                    dayBtn.setBackground(accent);
                    dayBtn.setForeground(Color.WHITE);
                    dayBtn.setFont(UiTheme.FONT_BOLD);
                } else if (current.equals(today)) {
                    dayBtn.setBackground(UiTheme.INFO_BG);
                    dayBtn.setForeground(UiTheme.INFO);
                    dayBtn.setFont(UiTheme.FONT_BOLD);
                } else {
                    dayBtn.setBackground(UiTheme.SURFACE);
                    dayBtn.setForeground(UiTheme.TEXT);
                }

                dayBtn.addActionListener(ev -> {
                    setDate(current);
                    popup.setVisible(false);
                });
                grid.add(dayBtn);
            }

            int totalCells = 7 + offset + ym.lengthOfMonth();
            while (totalCells < 49) {
                grid.add(new JLabel(""));
                totalCells++;
            }

            grid.revalidate();
            grid.repaint();
        };

        prevYear.addActionListener(e -> {
            viewing[0] = viewing[0].minusYears(1);
            rebuildGrid.run();
        });
        prevMonth.addActionListener(e -> {
            viewing[0] = viewing[0].minusMonths(1);
            rebuildGrid.run();
        });
        nextMonth.addActionListener(e -> {
            viewing[0] = viewing[0].plusMonths(1);
            rebuildGrid.run();
        });
        nextYear.addActionListener(e -> {
            viewing[0] = viewing[0].plusYears(1);
            rebuildGrid.run();
        });

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        footer.setOpaque(false);
        JButton todayBtn = UiTheme.outlineButton("Hoy");
        todayBtn.setMargin(new Insets(3, 10, 3, 10));
        todayBtn.addActionListener(e -> {
            setDate(LocalDate.now());
            popup.setVisible(false);
        });
        footer.add(todayBtn);

        if (optional) {
            JButton clearBtn = UiTheme.outlineButton("Limpiar");
            clearBtn.setMargin(new Insets(3, 10, 3, 10));
            clearBtn.addActionListener(e -> {
                setDate(null);
                popup.setVisible(false);
            });
            footer.add(clearBtn);
        }

        rebuildGrid.run();
        wrapper.add(header, BorderLayout.NORTH);
        wrapper.add(grid, BorderLayout.CENTER);
        wrapper.add(footer, BorderLayout.SOUTH);

        popup.add(wrapper);
        popup.show(this, 0, getHeight() + 2);
    }

    private static JButton smallNavBtn(String text) {
        JButton btn = new JButton(text);
        btn.setFont(UiTheme.FONT_BOLD);
        btn.setMargin(new Insets(2, 6, 2, 6));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Icono vectorial de calendario dibujado con Graphics2D para evitar glifos Unicode faltantes.
     */
    private static final class CalendarIcon implements Icon {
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
            // Marco exterior del calendario
            g2.drawRoundRect(x + 1, y + 3, 11, 10, 2, 2);
            // Barra superior y anillas
            g2.drawLine(x + 1, y + 6, x + 12, y + 6);
            g2.drawLine(x + 4, y + 1, x + 4, y + 4);
            g2.drawLine(x + 9, y + 1, x + 9, y + 4);
            // Pequeños cuadros de días
            g2.fillRect(x + 3, y + 8, 2, 2);
            g2.fillRect(x + 6, y + 8, 2, 2);
            g2.fillRect(x + 9, y + 8, 2, 2);
            g2.fillRect(x + 3, y + 10, 2, 2);
            g2.fillRect(x + 6, y + 10, 2, 2);
            g2.dispose();
        }
    }
}
