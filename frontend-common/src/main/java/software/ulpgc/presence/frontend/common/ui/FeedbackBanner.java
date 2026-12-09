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
            String prefix = "HTTP " + api.status() + " · " + api.errorCode();
            applyStyle(UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5), prefix, api.getMessage());
        } else {
            String msg = throwable != null && throwable.getMessage() != null
                    ? throwable.getMessage()
                    : String.valueOf(throwable);
            applyStyle(UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5), "Error", msg);
        }
    }

    public void clear() {
        setVisible(false);
    }

    private void applyStyle(Color bg, Color fg, Color border, String title, String details) {
        setBackground(bg);
        setBorder(new CompoundBorder(
                new LineBorder(border, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));
        messageLabel.setForeground(fg);
        String safeTitle = escape(title);
        String safeDetails = escape(details);
        messageLabel.setText("<html><b>" + safeTitle + "</b> " + safeDetails + "</html>");
        setVisible(true);
        revalidate();
        repaint();
    }

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
