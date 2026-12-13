package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

/**
 * Renderizador de celdas con badges redondeados tipo píldora para estados y tipos.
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

        String lower = text.toLowerCase();
        if (lower.contains("presente") || lower.contains("completado") || lower.contains("resuelta")
                || lower.equals("in") || lower.equals("entrada") || lower.contains("corrido")) {
            bg = UiTheme.SUCCESS_BG;
            fg = UiTheme.SUCCESS;
        } else if (lower.contains("guardia") || lower.contains("turnos")) {
            bg = UiTheme.PURPLE_BG;
            fg = UiTheme.PURPLE;
        } else if (lower.contains("retraso") || lower.contains("anticipada") || lower.contains("partido")) {
            bg = UiTheme.WARNING_BG;
            fg = UiTheme.WARNING;
        } else if (lower.contains("ausente") || lower.contains("incidencia") || lower.contains("pendiente")
                || lower.contains("abierta") || lower.equals("out") || lower.equals("salida")) {
            bg = UiTheme.DANGER_BG;
            fg = UiTheme.DANGER;
        } else if (lower.contains("descanso") || lower.contains("festivo") || lower.contains("justificada")
                || lower.contains("permiso")) {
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

        // Fondo de la celda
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
