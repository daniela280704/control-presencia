package software.ulpgc.presence.frontend.common.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

public final class UiTheme {

    public static final Color BG = new Color(0xF6F8FB);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = new Color(0xF8FAFC);
    public static final Color BORDER = new Color(0xE2E8F0);
    public static final Color BORDER_STRONG = new Color(0xCBD5E1);
    public static final Color TEXT = new Color(0x0F172A);
    public static final Color TEXT_MUTED = new Color(0x64748B);

    public static final Color PRIMARY = new Color(0x4338CA);
    public static final Color PRIMARY_DARK = new Color(0x3730A3);
    public static final Color ACCENT_FICHAJE = PRIMARY;
    public static final Color ACCENT_CONSULTA = PRIMARY;
    public static final Color ACCENT_HORARIOS = PRIMARY;

    public static final Color SUCCESS = new Color(0x15803D);
    public static final Color SUCCESS_BG = new Color(0xDCFCE7);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color DANGER_BG = new Color(0xFEE2E2);
    public static final Color WARNING = new Color(0xB45309);
    public static final Color WARNING_BG = new Color(0xFEF3C7);
    public static final Color INFO = new Color(0x1D4ED8);
    public static final Color INFO_BG = new Color(0xDBEAFE);
    public static final Color PURPLE = new Color(0x7C3AED);
    public static final Color PURPLE_BG = new Color(0xEDE9FE);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_KPI = new Font("Segoe UI", Font.BOLD, 25);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 13);

    private UiTheme() {
    }

    public static void install(Color accent) {
        try {
            UIManager.put("Component.arc", 10);
            UIManager.put("Button.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.focusColor", accent);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("TabbedPane.selectedBackground", SURFACE);
            UIManager.put("TabbedPane.selectedForeground", accent);
            UIManager.put("TabbedPane.underlineColor", accent);
            UIManager.put("TabbedPane.tabHeight", 38);
            UIManager.put("TabbedPane.tabInsets", new Insets(6, 16, 6, 16));
            UIManager.put("TabbedPane.contentSeparatorColor", BORDER);
            UIManager.put("Table.rowHeight", 38);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.gridColor", new Color(0xF1F5F9));
            UIManager.put("Table.alternateRowColor", new Color(0xFAFBFD));
            UIManager.put("TableHeader.font", new Font("Segoe UI", Font.BOLD, 12));
            UIManager.put("TableHeader.height", 36);
            UIManager.put("TableHeader.separatorColor", BORDER);
            UIManager.put("defaultFont", FONT_BODY);
            FlatLightLaf.setup();
        } catch (Exception ignored) {
        }
    }

    public static JPanel createCard(String title, String subtitle) {
        RoundedCardPanel card = new RoundedCardPanel(14, SURFACE, BORDER);
        card.setLayout(new BorderLayout(0, 14));
        card.setBorder(new EmptyBorder(18, 20, 18, 20));

        if (title != null && !title.isBlank()) {
            JPanel header = new JPanel(new BorderLayout(0, 3));
            header.setOpaque(false);
            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(FONT_SECTION);
            titleLbl.setForeground(TEXT);
            header.add(titleLbl, BorderLayout.NORTH);

            if (subtitle != null && !subtitle.isBlank()) {
                JLabel subLbl = new JLabel(subtitle);
                subLbl.setFont(FONT_SMALL);
                subLbl.setForeground(TEXT_MUTED);
                header.add(subLbl, BorderLayout.SOUTH);
            }
            card.add(header, BorderLayout.NORTH);
        }
        return card;
    }

    public static Border cardBorder(int padding) {
        return new CompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(padding, padding, padding, padding)
        );
    }

    public static JPanel createKpiCard(String label, JLabel valueLabel, String hint, Color valueColor) {
        Color stripe = valueColor != null ? valueColor : ACCENT_CONSULTA;
        RoundedCardPanel card = new RoundedCardPanel(14, SURFACE, BORDER, stripe);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(14, 18, 14, 14));
        card.setMinimumSize(new Dimension(115, 100));
        card.setPreferredSize(new Dimension(170, 100));

        JLabel title = new JLabel(label.toUpperCase());
        title.setFont(new Font("Segoe UI", Font.BOLD, 11));
        title.setForeground(TEXT_MUTED);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        valueLabel.setFont(FONT_KPI);
        valueLabel.setForeground(valueColor != null ? valueColor : TEXT);
        valueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel hintLbl = new JLabel(hint);
        hintLbl.setFont(FONT_SMALL);
        hintLbl.setForeground(TEXT_MUTED);
        hintLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(title);
        card.add(Box.createVerticalStrut(4));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(2));
        card.add(hintLbl);
        return card;
    }

    public static JButton primaryButton(String text, Color accent) {
        JButton btn = new JButton(text);
        btn.setBackground(accent);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setMargin(new Insets(7, 16, 7, 16));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton outlineButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(SURFACE);
        btn.setForeground(TEXT);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setMargin(new Insets(7, 14, 7, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton dangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(DANGER);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setMargin(new Insets(7, 16, 7, 16));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static void styleTabs(JTabbedPane tabs, Color accent) {
        tabs.setFont(FONT_BOLD);
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        String hex = String.format("#%06X", accent.getRGB() & 0xFFFFFF);
        tabs.putClientProperty("FlatLaf.style",
                "selectedForeground: " + hex
                        + "; underlineColor: " + hex
                        + "; inactiveUnderlineColor: " + hex
                        + "; focusColor: " + hex);
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(38);
        table.setFont(FONT_BODY);
        table.setSelectionBackground(new Color(0xEEF2FF));
        table.setSelectionForeground(TEXT);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(0xF1F5F9));
        table.setIntercellSpacing(new Dimension(10, 1));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(SURFACE_ALT);
        table.getTableHeader().setForeground(TEXT_MUTED);
        table.setAutoCreateRowSorter(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
    }

    public static void configureColumnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnModel().getColumnCount(); i++) {
            var col = table.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
            col.setMinWidth(Math.max(65, widths[i] - 25));
        }
    }

    public static JSplitPane createHorizontalSplit(Component left, Component right, int dividerLocation, double resizeWeight) {
        if (left instanceof JComponent jc) {
            jc.setMinimumSize(new Dimension(220, 200));
        }
        if (right instanceof JComponent jc) {
            jc.setMinimumSize(new Dimension(240, 200));
        }
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setDividerLocation(dividerLocation);
        split.setResizeWeight(resizeWeight);
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(true);
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerSize(10);
        return split;
    }

    public static void applyResponsiveWindowBounds(JFrame frame, int preferredWidth, int preferredHeight, int minWidth, int minHeight) {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(preferredWidth, Math.max(minWidth, screen.width - 40));
        int height = Math.min(preferredHeight, Math.max(minHeight, screen.height - 40));
        frame.setMinimumSize(new Dimension(Math.min(minWidth, screen.width - 20), Math.min(minHeight, screen.height - 20)));
        frame.setSize(width, height);
        frame.setLocationRelativeTo(null);
    }

    public static JScrollPane wrapCardScroll(JComponent content) {
        ViewportWidthPanel wrapper = new ViewportWidthPanel(content);
        JScrollPane scroll = new JScrollPane(
                wrapper,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }

    /**
     * Envuelve una JTable a su altura completa (sin scroll vertical interno), mostrando una barra
     * de desplazamiento horizontal sincronizada en la parte superior (y también abajo) cuando la
     * tabla supera el ancho visible, soportando Shift+rueda para desplazarse en horizontal y
     * reenviando la rueda vertical al scroll general de la página.
     */
    public static JComponent wrapTableFullHeight(JTable table) {
        JScrollPane scroll = new JScrollPane(
                table,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
        ) {
            @Override
            public Dimension getPreferredSize() {
                int rows = Math.max(1, table.getRowCount());
                int headerH = table.getTableHeader() != null
                        ? Math.max(36, table.getTableHeader().getPreferredSize().height)
                        : 36;
                int rowH = Math.max(32, table.getRowHeight());
                int hBar = 16;
                int totalH = headerH + (rows * rowH) + hBar + 8;
                Dimension base = super.getPreferredSize();
                return new Dimension(Math.max(200, base.width), totalH);
            }
        };
        scroll.setBorder(new LineBorder(BORDER, 1, true));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(SURFACE);
        scroll.setWheelScrollingEnabled(false);
        scroll.getHorizontalScrollBar().setUnitIncrement(28);
        scroll.getHorizontalScrollBar().setBlockIncrement(120);

        JScrollBar topHBar = new JScrollBar(Adjustable.HORIZONTAL);
        topHBar.setModel(scroll.getHorizontalScrollBar().getModel());
        topHBar.setUnitIncrement(28);
        topHBar.setBlockIncrement(120);
        topHBar.setVisible(false);

        JPanel container = new JPanel(new BorderLayout(0, 4));
        container.setOpaque(false);
        container.add(topHBar, BorderLayout.NORTH);
        container.add(scroll, BorderLayout.CENTER);

        Runnable syncTopBar = () -> {
            BoundedRangeModel m = scroll.getHorizontalScrollBar().getModel();
            boolean needsHScroll = m.getMaximum() > m.getMinimum() && m.getExtent() < (m.getMaximum() - m.getMinimum());
            if (topHBar.isVisible() != needsHScroll) {
                topHBar.setVisible(needsHScroll);
                container.revalidate();
            }
        };

        scroll.getHorizontalScrollBar().getModel().addChangeListener(e -> syncTopBar.run());
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                syncTopBar.run();
            }
        });

        Runnable revalidateTree = () -> {
            syncTopBar.run();
            scroll.revalidate();
            container.revalidate();
            Container parent = container.getParent();
            while (parent != null) {
                parent.revalidate();
                parent = parent.getParent();
            }
        };

        table.getModel().addTableModelListener(e -> {
            if (SwingUtilities.isEventDispatchThread()) {
                revalidateTree.run();
            } else {
                SwingUtilities.invokeLater(revalidateTree);
            }
        });

        scroll.addMouseWheelListener(e -> {
            if (e.isShiftDown()) {
                JScrollBar hBar = scroll.getHorizontalScrollBar();
                hBar.setValue(hBar.getValue() + (e.getWheelRotation() * 48));
                e.consume();
                return;
            }
            Container parent = container.getParent();
            while (parent != null && !(parent instanceof JScrollPane)) {
                parent = parent.getParent();
            }
            if (parent != null) {
                parent.dispatchEvent(SwingUtilities.convertMouseEvent(scroll, e, parent));
            }
        });
        return container;
    }

    /**
     * Activa sincronización automática silenciosa al volver el foco a la ventana y cada pocos segundos.
     */
    public static Timer attachAutoSync(JFrame frame, Runnable silentSync, int intervalMs) {
        long[] lastTriggerMs = {0L};
        Runnable debounced = () -> {
            long now = System.currentTimeMillis();
            if (now - lastTriggerMs[0] < 1500) {
                return;
            }
            lastTriggerMs[0] = now;
            silentSync.run();
        };

        frame.addWindowFocusListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowGainedFocus(java.awt.event.WindowEvent e) {
                debounced.run();
            }
        });

        Timer timer = new Timer(intervalMs, e -> {
            if (frame.isDisplayable() && frame.isShowing()) {
                debounced.run();
            }
        });
        timer.setInitialDelay(intervalMs);
        timer.start();
        return timer;
    }

    public static JLabel fieldLabel(String text) {
        JLabel lbl = new JLabel(text.toUpperCase());
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(TEXT_MUTED);
        return lbl;
    }

    /**
     * Tarjeta moderna con esquinas redondeadas, sombra inferior muy sutil y banda lateral opcional.
     */
    public static class RoundedCardPanel extends JPanel {
        private final int radius;
        private final Color fillColor;
        private final Color strokeColor;
        private final Color accentStripe;

        public RoundedCardPanel(int radius, Color fillColor, Color strokeColor) {
            this(radius, fillColor, strokeColor, null);
        }

        public RoundedCardPanel(int radius, Color fillColor, Color strokeColor, Color accentStripe) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            this.accentStripe = accentStripe;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            // Sombra inferior muy sutil
            g2.setColor(new Color(15, 23, 42, 12));
            g2.fillRoundRect(1, 3, w - 2, h - 3, radius, radius);

            // Fondo de la tarjeta
            g2.setColor(fillColor);
            g2.fillRoundRect(0, 0, w - 1, h - 3, radius, radius);

            // Banda lateral de acento en tarjetas KPI
            if (accentStripe != null) {
                Shape oldClip = g2.getClip();
                g2.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w - 1, h - 3, radius, radius));
                g2.setColor(accentStripe);
                g2.fillRect(0, 0, 5, h - 3);
                g2.setClip(oldClip);
            }

            // Borde hairline nítido
            g2.setColor(strokeColor);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, w - 1, h - 3, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Contenedor Scrollable que ajusta su ancho al viewport para evitar scroll horizontal en formularios.
     */
    private static final class ViewportWidthPanel extends JPanel implements Scrollable {

        private ViewportWidthPanel(JComponent child) {
            super(new BorderLayout());
            setOpaque(false);
            add(child, BorderLayout.NORTH);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(60, visibleRect.height - 20);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
