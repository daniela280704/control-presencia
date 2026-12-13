package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;

public class AppHeaderPanel extends JPanel {

    private final PillLabel healthPill = new PillLabel("● Conectando...");
    private final String apiBaseUrl;

    public AppHeaderPanel(String badgeText, String title, String subtitle, String apiBaseUrl, Color accent, Runnable onRefresh) {
        super(new BorderLayout(14, 0));
        this.apiBaseUrl = apiBaseUrl;
        setBackground(UiTheme.SURFACE);
        setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, UiTheme.BORDER),
                new EmptyBorder(12, 20, 12, 20)
        ));

        BrandBadge mark = new BrandBadge(badgeText, accent);
        JPanel markWrap = new JPanel(new GridBagLayout());
        markWrap.setOpaque(false);
        markWrap.add(mark);

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        titles.setMinimumSize(new Dimension(120, 42));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(UiTheme.FONT_TITLE);
        titleLbl.setForeground(UiTheme.TEXT);
        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(UiTheme.FONT_SMALL);
        subLbl.setForeground(UiTheme.TEXT_MUTED);
        titles.add(titleLbl);
        titles.add(subLbl);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        right.setOpaque(false);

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
        healthPill.setPill("● Conectando...", UiTheme.SURFACE_ALT, UiTheme.TEXT_MUTED, UiTheme.BORDER);
        healthPill.setToolTipText("Conectando con " + apiBaseUrl);
    }

    public void setHealthOnline(HealthStatus status) {
        String ver = status != null && status.version() != null ? status.version() : "OK";
        healthPill.setPill("● Conectado", UiTheme.SUCCESS_BG, UiTheme.SUCCESS, new Color(0x86EFAC));
        healthPill.setToolTipText("Servidor activo · v" + ver + " · " + apiBaseUrl);
    }

    public void setHealthOffline() {
        healthPill.setPill("● Sin conexión", UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5));
        healthPill.setToolTipText("No se pudo conectar con " + apiBaseUrl);
    }

    private static final class BrandBadge extends JComponent {
        private final String text;
        private final Color accent;

        private BrandBadge(String text, Color accent) {
            this.text = text;
            this.accent = accent;
            setPreferredSize(new Dimension(42, 42));
            setMinimumSize(new Dimension(42, 42));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(0, 0, accent, getWidth(), getHeight(), accent.darker());
            g2.setPaint(gp);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);

            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 15));
            FontMetrics fm = g2.getFontMetrics();
            int tx = (getWidth() - fm.stringWidth(text)) / 2;
            int ty = ((getHeight() - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(text, tx, ty);
            g2.dispose();
        }
    }

    private static final class PillLabel extends JLabel {
        private Color bg = UiTheme.SURFACE_ALT;
        private Color borderCol = UiTheme.BORDER;

        private PillLabel(String text) {
            super(text, SwingConstants.CENTER);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setBorder(new EmptyBorder(6, 14, 6, 14));
            setOpaque(false);
        }

        private void setPill(String text, Color bg, Color fg, Color borderCol) {
            setText(text);
            setForeground(fg);
            this.bg = bg;
            this.borderCol = borderCol;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int h = getHeight() - 1;
            int w = getWidth() - 1;
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, w, h, h, h);
            g2.setColor(borderCol);
            g2.drawRoundRect(0, 0, w, h, h, h);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
