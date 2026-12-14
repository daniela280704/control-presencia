package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.ApiContractException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class FeedbackBanner extends JPanel {

    private final JLabel messageLabel = new JLabel();
    private final CloseButton closeButton = new CloseButton();
    private Color bannerBg = UiTheme.INFO_BG;
    private Color bannerFg = UiTheme.INFO;
    private Color bannerBorder = new Color(0x93C5FD);

    public FeedbackBanner() {
        super(new BorderLayout(12, 0));
        setVisible(false);
        messageLabel.setFont(UiTheme.FONT_BODY);
        closeButton.addActionListener(e -> clear());
        add(messageLabel, BorderLayout.CENTER);
        add(closeButton, BorderLayout.EAST);
    }

    public void showSuccess(String title, String details) {
        applyStyle(UiTheme.SUCCESS_BG, UiTheme.SUCCESS, new Color(0x86EFAC), title, details);
    }

    public void showInfo(String title, String details) {
        applyStyle(UiTheme.INFO_BG, UiTheme.INFO, new Color(0x93C5FD), title, details);
    }

    public void showError(String title, String details) {
        applyStyle(UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5), title, details);
    }

    public void showError(Throwable throwable) {
        if (throwable instanceof ApiContractException api) {
            String title = friendlyErrorTitle(api.errorCode());
            String details = cleanErrorDetails(api.getMessage());
            applyStyle(UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5), title, details);
        } else {
            String raw = throwable != null && throwable.getMessage() != null && !throwable.getMessage().isBlank()
                    ? throwable.getMessage()
                    : "Ha ocurrido un error inesperado. Inténtalo de nuevo.";
            applyStyle(UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5), "No se pudo completar la acción.", cleanErrorDetails(raw));
        }
    }

    private static String friendlyErrorTitle(String errorCode) {
        if (errorCode == null) {
            return "No se pudo completar la acción.";
        }
        return switch (errorCode) {
            case "EMPLOYEE_NOT_FOUND" -> "Persona no encontrada.";
            case "SCHEDULE_NOT_FOUND" -> "Horario no encontrado.";
            case "RESOURCE_NOT_FOUND" -> "No se encontró el registro.";
            case "SCHEDULE_NOT_ASSIGNED" -> "Sin horario asignado.";
            case "DATE_OUT_OF_PERIOD" -> "Fecha fuera de periodo.";
            case "DUPLICATE_CLOCK_EVENT" -> "Fichaje duplicado.";
            case "INCOHERENT_CLOCK_EVENT" -> "No se puede registrar este fichaje.";
            case "INVALID_DATA" -> "Revisa los datos introducidos.";
            case "BACKEND_UNREACHABLE" -> "Sin conexión con el servidor.";
            case "REQUEST_INTERRUPTED" -> "Operación interrumpida.";
            case "DESERIALIZATION_ERROR", "SERIALIZATION_ERROR" -> "Error de comunicación.";
            default -> "No se pudo completar la acción.";
        };
    }

    private static String cleanErrorDetails(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = raw.trim();
        for (String prefix : new String[]{"Fichaje duplicado: ", "Fichaje incoherente: ", "Error interno inesperado: "}) {
            if (cleaned.startsWith(prefix)) {
                cleaned = cleaned.substring(prefix.length());
                if (!cleaned.isEmpty()) {
                    cleaned = Character.toUpperCase(cleaned.charAt(0)) + cleaned.substring(1);
                }
            }
        }
        return cleaned;
    }

    public void clear() {
        setVisible(false);
        revalidate();
        repaint();
    }

    private void applyStyle(Color bg, Color fg, Color border, String title, String details) {
        this.bannerBg = bg;
        this.bannerFg = fg;
        this.bannerBorder = border;
        setOpaque(false);
        setBorder(new EmptyBorder(10, 16, 10, 12));
        messageLabel.setForeground(fg);
        closeButton.setIconColor(fg);
        String safeTitle = escape(title);
        String safeDetails = escape(details);
        messageLabel.setText("<html><b>" + safeTitle + "</b> " + safeDetails + "</html>");
        setVisible(true);
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(bannerBg);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.setColor(bannerBorder);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.dispose();
        super.paintComponent(g);
    }

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static final class CloseButton extends JButton {
        private Color iconColor = UiTheme.INFO;
        private boolean hovered;

        private CloseButton() {
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Cerrar aviso");
            setPreferredSize(new Dimension(26, 26));
            setMinimumSize(new Dimension(26, 26));
            setMaximumSize(new Dimension(26, 26));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override
                public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        private void setIconColor(Color color) {
            this.iconColor = color != null ? color : UiTheme.TEXT_MUTED;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            if (hovered) {
                g2.setColor(new Color(iconColor.getRed(), iconColor.getGreen(), iconColor.getBlue(), 28));
                g2.fillOval(2, 2, w - 4, h - 4);
            }
            g2.setColor(iconColor);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int pad = 8;
            g2.drawLine(pad, pad, w - pad, h - pad);
            g2.drawLine(w - pad, pad, pad, h - pad);
            g2.dispose();
        }
    }
}
