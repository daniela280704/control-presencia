package software.ulpgc.presence.frontend.common.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;

public final class UiTheme {

    public static final Color BG = new Color(0xF1F5F9);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = new Color(0xF8FAFC);
    public static final Color BORDER = new Color(0xCBD5E1);
    public static final Color TEXT = new Color(0x0F172A);
    public static final Color TEXT_MUTED = new Color(0x475569);

    public static final Color ACCENT_FICHAJE = new Color(0x0F766E);
    public static final Color ACCENT_CONSULTA = new Color(0x4338CA);
    public static final Color ACCENT_HORARIOS = new Color(0xB45309);

    public static final Color SUCCESS = new Color(0x15803D);
    public static final Color SUCCESS_BG = new Color(0xDCFCE7);
    public static final Color DANGER = new Color(0xB91C1C);
    public static final Color DANGER_BG = new Color(0xFEE2E2);
    public static final Color WARNING = new Color(0xB45309);
    public static final Color WARNING_BG = new Color(0xFEF3C7);
    public static final Color INFO = new Color(0x1D4ED8);
    public static final Color INFO_BG = new Color(0xDBEAFE);
    public static final Color PURPLE = new Color(0x6D28D9);
    public static final Color PURPLE_BG = new Color(0xEDE9FE);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_KPI = new Font("Segoe UI", Font.BOLD, 24);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);

    private UiTheme() {
    }

    public static void install(Color accent) {
        try {
            UIManager.put("Component.arc", 10);
            UIManager.put("Button.arc", 10);
            UIManager.put("TextComponent.arc", 8);
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.focusColor", accent);
            UIManager.put("TabbedPane.selectedBackground", SURFACE);
            UIManager.put("TabbedPane.underlineColor", accent);
            UIManager.put("Table.rowHeight", 32);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.gridColor", new Color(0xE2E8F0));
            UIManager.put("TableHeader.font", FONT_BOLD);
            UIManager.put("defaultFont", FONT_BODY);
            FlatLightLaf.setup();
        } catch (Exception ignored) {
        }
    }

    public static JPanel createCard(String title, String subtitle) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(SURFACE);
        card.setBorder(cardBorder(16));

        if (title != null && !title.isBlank()) {
            JPanel header = new JPanel(new BorderLayout(0, 2));
            header.setOpaque(false);
            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(FONT_SECTION);
            titleLbl.setForeground(TEXT);
            header.add(titleLbl, BorderLayout.NORTH);

            if (subtitle != null && !subtitle.isBlank()) {
                JLabel subLbl = new JLabel(subtitle);
                subLbl.setFont(FONT_SMALL);
                subLbl.setForeground(TEXT_MUTED);
                header.add(subLbl, BorderLayout.SOUTH);
            }
            card.add(header, BorderLayout.NORTH);
        }
        return card;
    }

    public static Border cardBorder(int padding) {
        return new CompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(padding, padding, padding, padding)
        );
    }

    public static JPanel createKpiCard(String label, JLabel valueLabel, String hint, Color valueColor) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(SURFACE);
        card.setBorder(cardBorder(14));

        JLabel title = new JLabel(label.toUpperCase());
        title.setFont(new Font("Segoe UI", Font.BOLD, 11));
        title.setForeground(TEXT_MUTED);

        valueLabel.setFont(FONT_KPI);
        valueLabel.setForeground(valueColor != null ? valueColor : TEXT);

        JLabel hintLbl = new JLabel(hint);
        hintLbl.setFont(FONT_SMALL);
        hintLbl.setForeground(TEXT_MUTED);

        card.add(title, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(hintLbl, BorderLayout.SOUTH);
        return card;
    }

    public static JButton primaryButton(String text, Color accent) {
        JButton btn = new JButton(text);
        btn.setBackground(accent);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton outlineButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(SURFACE);
        btn.setForeground(TEXT);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton dangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(DANGER);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(32);
        table.setFont(FONT_BODY);
        table.setSelectionBackground(new Color(0xE0E7FF));
        table.setSelectionForeground(TEXT);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(8, 1));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(SURFACE_ALT);
        table.getTableHeader().setForeground(TEXT_MUTED);
        table.setAutoCreateRowSorter(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
    }

    public static void configureColumnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnModel().getColumnCount(); i++) {
            var col = table.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
            col.setMinWidth(Math.max(65, widths[i] - 25));
        }
    }

    public static JSplitPane createHorizontalSplit(Component left, Component right, int dividerLocation, double resizeWeight) {
        if (left instanceof JComponent jc) {
            jc.setMinimumSize(new Dimension(220, 200));
        }
        if (right instanceof JComponent jc) {
            jc.setMinimumSize(new Dimension(240, 200));
        }
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setDividerLocation(dividerLocation);
        split.setResizeWeight(resizeWeight);
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(true);
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerSize(10);
        return split;
    }

    public static void applyResponsiveWindowBounds(JFrame frame, int preferredWidth, int preferredHeight, int minWidth, int minHeight) {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(preferredWidth, Math.max(minWidth, screen.width - 40));
        int height = Math.min(preferredHeight, Math.max(minHeight, screen.height - 40));
        frame.setMinimumSize(new Dimension(Math.min(minWidth, screen.width - 20), Math.min(minHeight, screen.height - 20)));
        frame.setSize(width, height);
        frame.setLocationRelativeTo(null);
    }

    public static JScrollPane wrapCardScroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getHorizontalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    public static JLabel fieldLabel(String text) {
        JLabel lbl = new JLabel(text.toUpperCase());
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(TEXT_MUTED);
        return lbl;
    }
}
