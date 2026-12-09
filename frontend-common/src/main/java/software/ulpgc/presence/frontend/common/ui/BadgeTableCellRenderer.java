package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

public class BadgeTableCellRenderer extends DefaultTableCellRenderer {

    @Override
    public Component getTableCellRendererComponent(
            JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column
    ) {
        JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        String text = value != null ? value.toString() : "";
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        label.setBorder(new EmptyBorder(4, 8, 4, 8));

        if (!isSelected) {
            Color bg = UiTheme.SURFACE_ALT;
            Color fg = UiTheme.TEXT;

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

            label.setBackground(bg);
            label.setForeground(fg);
        }
        return label;
    }
}
