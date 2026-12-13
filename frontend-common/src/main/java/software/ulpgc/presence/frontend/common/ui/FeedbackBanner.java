package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.ApiContractException;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;

public class FeedbackBanner extends JPanel {

    private final JLabel messageLabel = new JLabel();

    public FeedbackBanner() {
        super(new BorderLayout());
        setVisible(false);
        messageLabel.setFont(UiTheme.FONT_BODY);
        add(messageLabel, BorderLayout.CENTER);
    }

    public void showSuccess(String title, String details) {
        applyStyle(UiTheme.SUCCESS_BG, UiTheme.SUCCESS, new Color(0x86EFAC), title, details);
    }

    public void showInfo(String title, String details) {
        applyStyle(UiTheme.INFO_BG, UiTheme.INFO, new Color(0x93C5FD), title, details);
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
    }

    private Color bannerBg = UiTheme.INFO_BG;
    private Color bannerBorder = new Color(0x93C5FD);

    private void applyStyle(Color bg, Color fg, Color border, String title, String details) {
        this.bannerBg = bg;
        this.bannerBorder = border;
        setOpaque(false);
        setBorder(new EmptyBorder(12, 16, 12, 16));
        messageLabel.setForeground(fg);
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
}
