package software.ulpgc.presence.frontend.app;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.PresenceModuleView;
import software.ulpgc.presence.frontend.common.ui.UiTheme;
import software.ulpgc.presence.frontend.common.ui.WrapLayout;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Contenedor unificado (Shell) que integra los 3 módulos frontend independientes
 * (Registro de Asistencia, Consulta e Incidencias, Horarios y Guardias) en una sola ventana.
 */
public class PresenceDesktopFrame extends JFrame {

    private final String apiBaseUrl;
    private final List<PresenceModuleView> modules;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cardLayout);
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    private final DynamicBrandBadge brandBadge = new DynamicBrandBadge("CP", UiTheme.ACCENT_FICHAJE);
    private final JLabel moduleTitleLabel = new JLabel("Control de Presencia");
    private final JLabel moduleSubtitleLabel = new JLabel();
    private final StatusPill healthPill = new StatusPill("● Conectando...");

    private PresenceModuleView activeModule;
    private final Timer autoSyncTimer;

    public PresenceDesktopFrame(PresenceGateway gateway, List<PresenceModuleView> modules) {
        super("Control de Presencia — Aplicación Unificada (3 Módulos)");
        this.apiBaseUrl = gateway.baseUrl();
        this.modules = List.copyOf(modules);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        UiTheme.applyResponsiveWindowBounds(this, 1280, 820, 700, 620);

        for (PresenceModuleView mod : this.modules) {
            mod.setHealthCallbacks(this::setHealthOnline, this::setHealthOffline);
            cardsPanel.add(mod.component(), mod.moduleKey());
        }

        buildLayout();
        if (!this.modules.isEmpty()) {
            selectModule(this.modules.get(0), false);
        }

        this.autoSyncTimer = UiTheme.attachAutoSync(this, this::refreshActiveModuleSilently, 8000);
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG);

        // Cabecera superior con marca dinámica y estado de conexión
        JPanel topRow = new JPanel(new BorderLayout(14, 0));
        topRow.setBackground(UiTheme.SURFACE);
        topRow.setBorder(new EmptyBorder(12, 20, 10, 20));

        JPanel badgeWrap = new JPanel(new GridBagLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(brandBadge);

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        moduleTitleLabel.setFont(UiTheme.FONT_TITLE);
        moduleTitleLabel.setForeground(UiTheme.TEXT);
        moduleSubtitleLabel.setFont(UiTheme.FONT_SMALL);
        moduleSubtitleLabel.setForeground(UiTheme.TEXT_MUTED);
        titles.add(moduleTitleLabel);
        titles.add(moduleSubtitleLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        right.setOpaque(false);
        healthPill.setPill("● Conectando...", UiTheme.SURFACE_ALT, UiTheme.TEXT_MUTED, UiTheme.BORDER);
        healthPill.setToolTipText("Conectando con " + apiBaseUrl);
        right.add(healthPill);

        topRow.add(badgeWrap, BorderLayout.WEST);
        topRow.add(titles, BorderLayout.CENTER);
        topRow.add(right, BorderLayout.EAST);

        // Barra de navegación horizontal de los 3 módulos (ocupa 0px de ancho lateral en media pantalla)
        JPanel navBar = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
        navBar.setBackground(UiTheme.SURFACE_ALT);
        navBar.setBorder(new CompoundBorder(
                new MatteBorder(1, 0, 1, 0, UiTheme.BORDER),
                new EmptyBorder(4, 16, 4, 16)
        ));

        for (PresenceModuleView mod : modules) {
            JButton btn = UiTheme.outlineButton(mod.moduleTitle());
            btn.setMargin(new Insets(7, 16, 7, 16));
            btn.addActionListener(e -> selectModule(mod, true));
            navButtons.put(mod.moduleKey(), btn);
            navBar.add(btn);
        }

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiTheme.SURFACE);
        header.add(topRow, BorderLayout.NORTH);
        header.add(navBar, BorderLayout.SOUTH);

        cardsPanel.setBackground(UiTheme.BG);
        root.add(header, BorderLayout.NORTH);
        root.add(cardsPanel, BorderLayout.CENTER);
        setContentPane(root);
    }

    public void selectModuleByIndex(int index) {
        if (index >= 0 && index < modules.size()) {
            selectModule(modules.get(index), false);
        }
    }

    private void selectModule(PresenceModuleView target, boolean refreshNow) {
        this.activeModule = target;
        cardLayout.show(cardsPanel, target.moduleKey());

        brandBadge.setBrand(target.moduleBadge(), target.moduleAccent());
        moduleTitleLabel.setText("Control de Presencia · " + target.moduleTitle());
        moduleSubtitleLabel.setText(target.moduleSubtitle());

        for (PresenceModuleView mod : modules) {
            JButton btn = navButtons.get(mod.moduleKey());
            if (btn == null) continue;
            if (mod == target) {
                btn.setBackground(mod.moduleAccent());
                btn.setForeground(Color.WHITE);
            } else {
                btn.setBackground(UiTheme.SURFACE);
                btn.setForeground(UiTheme.TEXT);
            }
        }

        if (refreshNow) {
            target.refreshSilently();
        }
    }

    public void loadInitialDataSync() {
        for (PresenceModuleView mod : modules) {
            mod.loadInitialDataSync();
        }
    }

    private void refreshActiveModuleSilently() {
        if (activeModule != null) {
            activeModule.refreshSilently();
        }
    }

    private void setHealthOnline(HealthStatus status) {
        String ver = status != null && status.version() != null ? status.version() : "OK";
        healthPill.setPill("● Conectado", UiTheme.SUCCESS_BG, UiTheme.SUCCESS, new Color(0x86EFAC));
        healthPill.setToolTipText("Servidor activo · v" + ver + " · " + apiBaseUrl);
    }

    private void setHealthOffline() {
        healthPill.setPill("● Sin conexión", UiTheme.DANGER_BG, UiTheme.DANGER, new Color(0xFCA5A5));
        healthPill.setToolTipText("No se pudo conectar con " + apiBaseUrl);
    }

    @Override
    public void dispose() {
        autoSyncTimer.stop();
        for (PresenceModuleView mod : modules) {
            mod.disposeModule();
        }
        super.dispose();
    }

    private static final class DynamicBrandBadge extends JComponent {
        private String text;
        private Color accent;

        private DynamicBrandBadge(String text, Color accent) {
            this.text = text;
            this.accent = accent;
            setPreferredSize(new Dimension(42, 42));
            setMinimumSize(new Dimension(42, 42));
        }

        private void setBrand(String text, Color accent) {
            this.text = text;
            this.accent = accent;
            repaint();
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

    private static final class StatusPill extends JLabel {
        private Color bg = UiTheme.SURFACE_ALT;
        private Color borderCol = UiTheme.BORDER;

        private StatusPill(String text) {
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
