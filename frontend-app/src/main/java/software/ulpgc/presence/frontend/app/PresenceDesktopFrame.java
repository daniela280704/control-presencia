package software.ulpgc.presence.frontend.app;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.PresenceModuleView;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

/**
 * Contenedor unificado (Shell) con menú lateral izquierdo en acordeón:
 * los 3 módulos principales se despliegan mostrando sus submódulos y el área
 * principal muestra una cabecera minimalista sin pestañas duplicadas.
 */
public class PresenceDesktopFrame extends JFrame {

    private static final int HEADER_HEIGHT = 66;
    private static final Color SIDEBAR_BG = new Color(0xEAEFF8);
    private static final Color SIDEBAR_HOVER = new Color(0xDFE7F4);
    private static final Color SIDEBAR_ACTIVE_MOD = new Color(0xE0E7F5);
    private static final Color SIDEBAR_BORDER = new Color(0xD5DFEE);
    private static final Color SIDEBAR_TEXT = UiTheme.TEXT;
    private static final Color SIDEBAR_MUTED = new Color(0x475569);
    private static final Color SIDEBAR_GUIDE = new Color(0xCBD5E1);

    private final String apiBaseUrl;
    private final List<PresenceModuleView> modules;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cardLayout);

    private final JPanel sidebarPanel = new JPanel(new BorderLayout());
    private final Map<String, ModuleSection> sections = new LinkedHashMap<>();

    private final JLabel breadcrumbModule = new JLabel();
    private final JLabel breadcrumbSubmodule = new JLabel();
    private final StatusPill healthPill = new StatusPill("● Conectando...");

    private PresenceModuleView activeModule;
    private int activeSubmoduleIndex = 0;
    private boolean sidebarVisible = true;
    private final javax.swing.Timer autoSyncTimer;

    public PresenceDesktopFrame(PresenceGateway gateway, List<PresenceModuleView> modules) {
        super("Control de Presencia");
        this.apiBaseUrl = gateway.baseUrl();
        this.modules = List.copyOf(modules);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        UiTheme.applyResponsiveWindowBounds(this, 1340, 840, 720, 620);

        for (PresenceModuleView mod : this.modules) {
            mod.setHealthCallbacks(this::setHealthOnline, this::setHealthOffline);
            mod.setSubmoduleSelectionListener(subIdx -> SwingUtilities.invokeLater(() -> {
                if (activeModule == mod) {
                    activeSubmoduleIndex = subIdx;
                    updateNavigationHighlights();
                }
            }));
            cardsPanel.add(mod.component(), mod.moduleKey());
        }

        buildLayout();
        if (!this.modules.isEmpty()) {
            selectModuleAndSubmodule(this.modules.get(0), 0, false);
        }

        this.autoSyncTimer = UiTheme.attachAutoSync(this, this::refreshActiveModuleSilently, 8000);
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG);

        buildSidebar();

        // Cabecera minimalista sobre el área de contenido
        JPanel topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setBackground(UiTheme.SURFACE);
        topBar.setPreferredSize(new Dimension(0, HEADER_HEIGHT));
        topBar.setMinimumSize(new Dimension(0, HEADER_HEIGHT));
        topBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, HEADER_HEIGHT));
        topBar.setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, SIDEBAR_BORDER),
                new EmptyBorder(0, 16, 0, 20)
        ));

        JButton toggleSidebarBtn = UiTheme.outlineButton("");
        toggleSidebarBtn.setIcon(new MenuIcon());
        toggleSidebarBtn.setToolTipText("Mostrar u ocultar menú lateral");
        toggleSidebarBtn.setMargin(new Insets(6, 9, 6, 9));
        toggleSidebarBtn.addActionListener(e -> toggleSidebar());

        JPanel toggleWrap = new JPanel(new GridBagLayout());
        toggleWrap.setOpaque(false);
        toggleWrap.add(toggleSidebarBtn);

        JPanel breadcrumb = new JPanel(new GridLayout(2, 1, 0, 1));
        breadcrumb.setOpaque(false);
        breadcrumbModule.setFont(new Font("Segoe UI", Font.BOLD, 10));
        breadcrumbModule.setForeground(UiTheme.TEXT_MUTED);
        breadcrumbSubmodule.setFont(new Font("Segoe UI", Font.BOLD, 15));
        breadcrumbSubmodule.setForeground(UiTheme.TEXT);
        breadcrumb.add(breadcrumbModule);
        breadcrumb.add(breadcrumbSubmodule);

        JPanel breadcrumbWrap = new JPanel(new GridBagLayout());
        breadcrumbWrap.setOpaque(false);
        GridBagConstraints bc = new GridBagConstraints();
        bc.weightx = 1.0;
        bc.fill = GridBagConstraints.HORIZONTAL;
        bc.anchor = GridBagConstraints.WEST;
        breadcrumbWrap.add(breadcrumb, bc);

        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        healthPill.setPill("● Conectando...", UiTheme.SURFACE_ALT, UiTheme.TEXT_MUTED, UiTheme.BORDER);
        healthPill.setToolTipText("Conectando con " + apiBaseUrl);
        right.add(healthPill);

        topBar.add(toggleWrap, BorderLayout.WEST);
        topBar.add(breadcrumbWrap, BorderLayout.CENTER);
        topBar.add(right, BorderLayout.EAST);

        cardsPanel.setBackground(UiTheme.BG);

        JPanel mainArea = new JPanel(new BorderLayout());
        mainArea.setBackground(UiTheme.BG);
        mainArea.add(topBar, BorderLayout.NORTH);
        mainArea.add(cardsPanel, BorderLayout.CENTER);

        root.add(sidebarPanel, BorderLayout.WEST);
        root.add(mainArea, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void buildSidebar() {
        sidebarPanel.setBackground(SIDEBAR_BG);
        sidebarPanel.setPreferredSize(new Dimension(258, 600));
        sidebarPanel.setBorder(new MatteBorder(0, 0, 0, 1, SIDEBAR_BORDER));

        // Marca superior (misma altura exacta que topBar para alinear la línea divisoria)
        JPanel brandBox = new JPanel(new BorderLayout(12, 0));
        brandBox.setBackground(SIDEBAR_BG);
        brandBox.setPreferredSize(new Dimension(258, HEADER_HEIGHT));
        brandBox.setMinimumSize(new Dimension(258, HEADER_HEIGHT));
        brandBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, HEADER_HEIGHT));
        brandBox.setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, SIDEBAR_BORDER),
                new EmptyBorder(0, 18, 0, 18)
        ));

        BrandMark mark = new BrandMark();
        JPanel markWrap = new JPanel(new GridBagLayout());
        markWrap.setOpaque(false);
        markWrap.add(mark);

        JLabel appName = new JLabel("Control de Presencia");
        appName.setFont(new Font("Segoe UI", Font.BOLD, 15));
        appName.setForeground(UiTheme.TEXT);

        brandBox.add(markWrap, BorderLayout.WEST);
        brandBox.add(appName, BorderLayout.CENTER);

        // Lista acordeón de módulos y submódulos
        JPanel navStack = new JPanel();
        navStack.setBackground(SIDEBAR_BG);
        navStack.setLayout(new BoxLayout(navStack, BoxLayout.Y_AXIS));
        navStack.setBorder(new EmptyBorder(12, 10, 14, 10));

        for (int i = 0; i < modules.size(); i++) {
            PresenceModuleView mod = modules.get(i);
            boolean initiallyExpanded = (i == 0);
            ModuleSection section = createModuleSection(mod, initiallyExpanded);
            sections.put(mod.moduleKey(), section);
            navStack.add(section.container);
            navStack.add(Box.createVerticalStrut(6));
        }
        navStack.add(Box.createVerticalGlue());

        JScrollPane navScroll = new JScrollPane(
                navStack,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        navScroll.setBorder(null);
        navScroll.setOpaque(false);
        navScroll.getViewport().setBackground(SIDEBAR_BG);
        navScroll.getVerticalScrollBar().setUnitIncrement(16);

        // Pie discreto del sidebar
        JLabel footer = new JLabel("Arquitectura Hexagonal · Java 17");
        footer.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        footer.setForeground(UiTheme.TEXT_MUTED);
        footer.setBorder(new CompoundBorder(
                new MatteBorder(1, 0, 0, 0, SIDEBAR_BORDER),
                new EmptyBorder(12, 18, 12, 18)
        ));

        sidebarPanel.add(brandBox, BorderLayout.NORTH);
        sidebarPanel.add(navScroll, BorderLayout.CENTER);
        sidebarPanel.add(footer, BorderLayout.SOUTH);
    }

    private ModuleSection createModuleSection(PresenceModuleView mod, boolean initiallyExpanded) {
        JPanel container = new JPanel();
        container.setOpaque(false);
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setAlignmentX(Component.LEFT_ALIGNMENT);

        ModuleHeaderButton headerBtn = new ModuleHeaderButton(mod.moduleTitle(), mod.moduleAccent(), initiallyExpanded);

        JPanel subPanel = new JPanel();
        subPanel.setOpaque(false);
        subPanel.setLayout(new BoxLayout(subPanel, BoxLayout.Y_AXIS));
        subPanel.setBorder(new EmptyBorder(3, 14, 4, 2));
        subPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        subPanel.setVisible(initiallyExpanded);

        List<SubmoduleButton> subButtons = new ArrayList<>();
        List<String> subNames = mod.submoduleNames();
        for (int idx = 0; idx < subNames.size(); idx++) {
            final int subIndex = idx;
            SubmoduleButton subBtn = new SubmoduleButton(subNames.get(idx), mod.moduleAccent());
            subBtn.addActionListener(e -> selectModuleAndSubmodule(mod, subIndex, true));
            subButtons.add(subBtn);
            subPanel.add(subBtn);
            subPanel.add(Box.createVerticalStrut(2));
        }

        headerBtn.addActionListener(e -> {
            boolean nowExpanded = !subPanel.isVisible();
            subPanel.setVisible(nowExpanded);
            headerBtn.setExpanded(nowExpanded);
            sidebarPanel.revalidate();
            sidebarPanel.repaint();
        });

        container.add(headerBtn);
        container.add(subPanel);
        return new ModuleSection(mod, container, headerBtn, subPanel, subButtons);
    }

    private void toggleSidebar() {
        sidebarVisible = !sidebarVisible;
        sidebarPanel.setVisible(sidebarVisible);
        revalidate();
        repaint();
    }

    public void selectModuleByIndex(int moduleIndex) {
        selectModuleAndSubmoduleByIndex(moduleIndex, 0);
    }

    public void selectModuleAndSubmoduleByIndex(int moduleIndex, int submoduleIndex) {
        if (moduleIndex >= 0 && moduleIndex < modules.size()) {
            selectModuleAndSubmodule(modules.get(moduleIndex), submoduleIndex, false);
        }
    }

    private void selectModuleAndSubmodule(PresenceModuleView target, int subIndex, boolean refreshNow) {
        this.activeModule = target;
        this.activeSubmoduleIndex = Math.max(0, Math.min(subIndex, target.submoduleNames().size() - 1));

        // Garantizar que el módulo seleccionado esté desplegado en el acordeón
        ModuleSection activeSec = sections.get(target.moduleKey());
        if (activeSec != null && !activeSec.subPanel.isVisible()) {
            activeSec.subPanel.setVisible(true);
            activeSec.headerBtn.setExpanded(true);
        }

        cardLayout.show(cardsPanel, target.moduleKey());
        target.selectSubmodule(this.activeSubmoduleIndex);
        updateNavigationHighlights();

        if (refreshNow) {
            target.refreshSilently();
        }
    }

    private void updateNavigationHighlights() {
        if (activeModule == null) return;
        List<String> names = activeModule.submoduleNames();
        String subName = activeSubmoduleIndex >= 0 && activeSubmoduleIndex < names.size()
                ? names.get(activeSubmoduleIndex)
                : "";

        breadcrumbModule.setText(activeModule.moduleTitle().toUpperCase());
        breadcrumbSubmodule.setText(subName);
        breadcrumbSubmodule.setForeground(activeModule.moduleAccent());

        for (ModuleSection sec : sections.values()) {
            boolean isCurrentMod = sec.module == activeModule;
            sec.headerBtn.setActiveModule(isCurrentMod);
            for (int i = 0; i < sec.subButtons.size(); i++) {
                sec.subButtons.get(i).setActive(isCurrentMod && i == activeSubmoduleIndex);
            }
        }
        sidebarPanel.revalidate();
        sidebarPanel.repaint();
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

    private record ModuleSection(
            PresenceModuleView module,
            JPanel container,
            ModuleHeaderButton headerBtn,
            JPanel subPanel,
            List<SubmoduleButton> subButtons
    ) {
    }

    private static final class BrandMark extends JComponent {
        private BrandMark() {
            setPreferredSize(new Dimension(36, 36));
            setMinimumSize(new Dimension(36, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(0, 0, new Color(0x4F46E5), getWidth(), getHeight(), new Color(0x3730A3));
            g2.setPaint(gp);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            int tx = (getWidth() - fm.stringWidth("CP")) / 2;
            int ty = ((getHeight() - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString("CP", tx, ty);
            g2.dispose();
        }
    }

    private static final class ModuleHeaderButton extends JButton {
        private final String label;
        private final Color accent;
        private boolean expanded;
        private boolean activeModule;
        private boolean hovered;

        private ModuleHeaderButton(String label, Color accent, boolean expanded) {
            this.label = label;
            this.accent = accent;
            this.expanded = expanded;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(236, 38));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override
                public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        private void setExpanded(boolean expanded) {
            this.expanded = expanded;
            repaint();
        }

        private void setActiveModule(boolean activeModule) {
            this.activeModule = activeModule;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            if (hovered || activeModule) {
                g2.setColor(hovered ? SIDEBAR_HOVER : SIDEBAR_ACTIVE_MOD);
                g2.fillRoundRect(0, 1, w, h - 2, 10, 10);
            }

            // Punto indicador de estado del módulo
            g2.setColor(activeModule ? accent : new Color(0x94A3B8));
            g2.fillOval(12, (h - 8) / 2, 8, 8);

            // Título del módulo
            g2.setFont(new Font("Segoe UI", Font.BOLD, 13));
            g2.setColor(activeModule ? UiTheme.TEXT : SIDEBAR_MUTED);
            FontMetrics fm = g2.getFontMetrics();
            int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(label, 30, ty);

            // Flecha vectorial desplegable (chevron v / >)
            g2.setColor(UiTheme.TEXT_MUTED);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = w - 18;
            int cy = h / 2;
            if (expanded) {
                g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
            } else {
                g2.drawLine(cx - 2, cy - 4, cx + 2, cy);
                g2.drawLine(cx + 2, cy, cx - 2, cy + 4);
            }
            g2.dispose();
        }
    }

    private static final class SubmoduleButton extends JButton {
        private final String label;
        private final Color accent;
        private boolean active;
        private boolean hovered;

        private SubmoduleButton(String label, Color accent) {
            this.label = label;
            this.accent = accent;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(220, 33));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 33));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override
                public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        private void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            // Línea guía vertical sutil a la izquierda
            g2.setColor(active ? accent : SIDEBAR_GUIDE);
            g2.fillRoundRect(2, 4, 2, h - 8, 2, 2);

            if (active) {
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(10, 1, w - 12, h - 2, 8, 8);
                g2.setColor(new Color(0xC7D2FE));
                g2.drawRoundRect(10, 1, w - 13, h - 3, 8, 8);
            } else if (hovered) {
                g2.setColor(SIDEBAR_HOVER);
                g2.fillRoundRect(10, 1, w - 12, h - 2, 8, 8);
            }

            g2.setFont(new Font("Segoe UI", active ? Font.BOLD : Font.PLAIN, 12));
            g2.setColor(active ? UiTheme.PRIMARY_DARK : (hovered ? UiTheme.TEXT : SIDEBAR_MUTED));
            FontMetrics fm = g2.getFontMetrics();
            int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(label, 20, ty);
            g2.dispose();
        }
    }

    private static final class MenuIcon implements Icon {
        @Override
        public int getIconWidth() { return 14; }

        @Override
        public int getIconHeight() { return 14; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(UiTheme.TEXT);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x + 1, y + 3, x + 13, y + 3);
            g2.drawLine(x + 1, y + 7, x + 13, y + 7);
            g2.drawLine(x + 1, y + 11, x + 13, y + 11);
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
