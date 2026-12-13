package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;

public class AppHeaderPanel extends JPanel {

    private final JLabel healthPill = new JLabel("Conectando con backend...");

    public AppHeaderPanel(String badgeText, String title, String subtitle, String apiBaseUrl, Color accent, Runnable onRefresh) {
        super(new BorderLayout(12, 0));
        setBackground(UiTheme.SURFACE);
        setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, UiTheme.BORDER),
                new EmptyBorder(10, 16, 10, 16)
        ));

        JLabel mark = new JLabel(badgeText, SwingConstants.CENTER);
        mark.setOpaque(true);
        mark.setBackground(accent);
        mark.setForeground(Color.WHITE);
        mark.setFont(new Font("Segoe UI", Font.BOLD, 15));
        mark.setPreferredSize(new Dimension(40, 40));

        JPanel markWrap = new JPanel(new GridBagLayout());
        markWrap.setOpaque(false);
        markWrap.add(mark);

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        titles.setMinimumSize(new Dimension(120, 40));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(UiTheme.FONT_TITLE);
        titleLbl.setForeground(UiTheme.TEXT);
        JLabel subLbl = new JLabel(subtitle + "  ·  API: " + apiBaseUrl);
        subLbl.setFont(UiTheme.FONT_SMALL);
        subLbl.setForeground(UiTheme.TEXT_MUTED);
        titles.add(titleLbl);
        titles.add(subLbl);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        right.setOpaque(false);

        healthPill.setOpaque(true);
        healthPill.setFont(new Font("Segoe UI", Font.BOLD, 12));
        setHealthPending();
        right.add(healthPill);

        if (onRefresh != null) {
            JButton refreshBtn = UiTheme.outlineButton("Actualizar");
            refreshBtn.addActionListener(e -> onRefresh.run());
            right.add(refreshBtn);
        }

        add(markWrap, BorderLayout.WEST);
        add(titles, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
    }

    public void setHealthPending() {
        healthPill.setText("● Conectando...");
        healthPill.setBackground(UiTheme.SURFACE_ALT);
        healthPill.setForeground(UiTheme.TEXT_MUTED);
        healthPill.setBorder(new CompoundBorder(
                new LineBorder(UiTheme.BORDER, 1, true),
                new EmptyBorder(5, 12, 5, 12)
        ));
    }

    public void setHealthOnline(HealthStatus status) {
        String ver = status != null && status.version() != null ? status.version() : "OK";
        healthPill.setText("● Conectado");
        healthPill.setToolTipText("Servidor activo · versión " + ver);
        healthPill.setBackground(UiTheme.SUCCESS_BG);
        healthPill.setForeground(UiTheme.SUCCESS);
        healthPill.setBorder(new CompoundBorder(
                new LineBorder(new Color(0x86EFAC), 1, true),
                new EmptyBorder(5, 12, 5, 12)
        ));
    }

    public void setHealthOffline() {
        healthPill.setText("● Backend desconectado");
        healthPill.setBackground(UiTheme.DANGER_BG);
        healthPill.setForeground(UiTheme.DANGER);
        healthPill.setBorder(new CompoundBorder(
                new LineBorder(new Color(0xFCA5A5), 1, true),
                new EmptyBorder(5, 12, 5, 12)
        ));
    }
}
