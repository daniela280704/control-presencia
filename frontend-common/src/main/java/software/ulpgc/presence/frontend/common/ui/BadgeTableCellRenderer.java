package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.Locale;

/**
 * Table cell renderer that draws rounded pill badges for statuses and types.
 */
public class BadgeTableCellRenderer extends DefaultTableCellRenderer {

    private Color pillBg = UiTheme.SURFACE_ALT;
    private Color pillFg = UiTheme.TEXT;
    private boolean rowSelected = false;

    @Override
    public Component getTableCellRendererComponent(
            JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column
    ) {
        super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        String text = value != null ? value.toString() : "";
        setText(text);
        setHorizontalAlignment(SwingConstants.CENTER);
        setFont(new Font("Segoe UI", Font.BOLD, 12));
        this.rowSelected = isSelected;

        Color bg = UiTheme.SURFACE_ALT;
        Color fg = UiTheme.TEXT_MUTED;

        String lower = text.trim().toLowerCase(Locale.ROOT);
        if (lower.equals("present") || lower.equals("completed") || lower.equals("continuous shift")
                || lower.equals("clock in") || lower.equals("in") || lower.equals("resolved")) {
            bg = UiTheme.SUCCESS_BG;
            fg = UiTheme.SUCCESS;
        } else if (lower.equals("on guard") || lower.equals("shifts & guards")
                || lower.equals("on-call guard") || lower.equals("post-guard rest")) {
            bg = UiTheme.PURPLE_BG;
            fg = UiTheme.PURPLE;
        } else if (lower.equals("late") || lower.equals("late arrival") || lower.equals("early departure")
                || lower.equals("split shift") || lower.equals("justified")) {
            bg = UiTheme.WARNING_BG;
            fg = UiTheme.WARNING;
        } else if (lower.equals("absent") || lower.equals("absence") || lower.equals("incident")
                || lower.equals("pending clock-out") || lower.equals("missing clock-out")
                || lower.equals("clock out") || lower.equals("out") || lower.equals("open")) {
            bg = UiTheme.DANGER_BG;
            fg = UiTheme.DANGER;
        } else if (lower.equals("rest day") || lower.equals("holiday") || lower.equals("excused leave")) {
            bg = UiTheme.INFO_BG;
            fg = UiTheme.INFO;
        }

        this.pillBg = bg;
        this.pillFg = fg;
        setForeground(fg);
        setOpaque(true);
        if (!isSelected) {
            setBackground(row % 2 == 0 ? UiTheme.SURFACE : new Color(0xFAFBFD));
        }
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Cell background
        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());

        String text = getText();
        if (text != null && !text.isBlank()) {
            FontMetrics fm = g2.getFontMetrics(getFont());
            int textW = fm.stringWidth(text);
            int pillW = Math.min(getWidth() - 10, textW + 22);
            int pillH = Math.min(getHeight() - 10, 26);
            int px = (getWidth() - pillW) / 2;
            int py = (getHeight() - pillH) / 2;

            g2.setColor(rowSelected ? new Color(255, 255, 255, 220) : pillBg);
            g2.fillRoundRect(px, py, pillW, pillH, pillH, pillH);

            g2.setColor(pillFg);
            g2.setFont(getFont());
            int tx = (getWidth() - textW) / 2;
            int ty = py + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(text, Math.max(px + 6, tx), ty);
        }
        g2.dispose();
    }
}
