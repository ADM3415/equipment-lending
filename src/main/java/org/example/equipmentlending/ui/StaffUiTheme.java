package org.example.equipmentlending.ui;

import com.formdev.flatlaf.FlatLightLaf;
import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

/** Shared presentation settings; no business or database logic. */
final class StaffUiTheme {
    static final Color BACKGROUND = new Color(0xF1F5F9);
    static final Color SURFACE = Color.WHITE;
    static final Color INK = new Color(0x14283D);
    static final Color MUTED = new Color(0x53677B);
    static final Color ACCENT = new Color(0x087D78);
    static final Color LINE = new Color(0xD9E3EB);
    static final Color SIDEBAR = new Color(0x14283D);
    static final Color SIDEBAR_TEXT = new Color(0xD2DEEA);
    static final String BUSY = "workflowBusy";
    private static boolean installed;
    private StaffUiTheme() { }

    static void install() {
        if (installed) return;
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("TextField.margin", new Insets(7, 10, 7, 10));
        UIManager.put("Button.margin", new Insets(10, 18, 10, 18));
        installed = true;
    }

    static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, (float) size));
        label.setForeground(color);
        return label;
    }

    static Border cardBorder(int padding) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE, 1, true),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    static JPanel heading(String section, String title, String subtitle) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.anchor = GridBagConstraints.WEST;
        c.gridy = 0; c.insets = new Insets(0, 0, 7, 0);
        panel.add(label(section, 12, true, ACCENT), c);
        c.gridy++; c.insets = new Insets(0, 0, 5, 0);
        panel.add(label(title, 29, true, INK), c);
        c.gridy++; c.insets = new Insets(0, 0, 0, 0);
        panel.add(label(subtitle, 14, false, MUTED), c);
        return panel;
    }

    static Icon icon(int kind, Color color, int size) {
        return new Icon() {
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.translate(x, y); g.scale(size / 24.0, size / 24.0);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(color); g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (kind) {
                    case 0 -> { for (int i=0;i<2;i++) for(int j=0;j<2;j++) g.drawRoundRect(3+10*i,3+10*j,7,7,2,2); }
                    case 1 -> { g.drawRoundRect(3,3,18,18,3,3); g.drawLine(7,12,17,12); g.drawLine(12,7,12,17); }
                    case 2 -> { g.drawLine(4,9,10,3); g.drawLine(4,9,10,15); g.drawLine(4,9,15,9); g.drawArc(10,9,11,11,-90,180); g.drawLine(15,20,6,20); }
                    case 3 -> { g.drawPolygon(new int[]{12,22,2},new int[]{2,21,21},3); g.drawLine(12,8,12,14); g.fillOval(11,17,2,2); }
                    case 4 -> { g.drawOval(3,3,18,18); g.drawLine(7,12,11,16); g.drawLine(11,16,17,8); }
                    case 5 -> { g.drawRoundRect(2,5,20,14,3,3); g.drawLine(2,10,22,10); g.drawLine(6,15,10,15); }
                    case 6 -> { g.drawRoundRect(5,2,14,20,2,2); g.drawLine(8,7,16,7); g.drawLine(8,12,16,12); g.drawLine(8,17,13,17); }
                    default -> { g.drawLine(5,12,19,12); g.drawLine(14,7,19,12); g.drawLine(14,17,19,12); }
                }
                g.dispose();
            }
        };
    }

    static JButton navigationCard(int kind, String category, String title, String description, Runnable action) {
        JButton button = new JButton();
        button.setLayout(new BorderLayout(8, 8));
        button.setBackground(SURFACE); button.setForeground(INK);
        button.setMargin(new Insets(16, 18, 16, 18));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        JLabel symbol = new JLabel(icon(kind, ACCENT, 26)); symbol.setHorizontalAlignment(SwingConstants.LEFT);
        top.add(symbol, BorderLayout.WEST);
        JLabel arrow = new JLabel(icon(7, MUTED, 18)); top.add(arrow, BorderLayout.EAST);
        JPanel words = new JPanel(new GridBagLayout()); words.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints(); c.gridx=0; c.weightx=1; c.fill=GridBagConstraints.HORIZONTAL;
        c.gridy=0; c.insets=new Insets(0,0,4,0); words.add(label(category, 11, true, ACCENT),c);
        c.gridy++; words.add(label(title, 18, true, INK),c);
        c.gridy++; c.insets=new Insets(0,0,0,0); words.add(label(description, 13, false, MUTED),c);
        button.add(top, BorderLayout.NORTH); button.add(words, BorderLayout.CENTER);
        button.setPreferredSize(new Dimension(280, 125));
        button.getAccessibleContext().setAccessibleName(title);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static JPanel card(String title, Component body) {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setBackground(SURFACE); panel.setBorder(cardBorder(18));
        panel.add(label(title, 16, true, INK), BorderLayout.NORTH);
        panel.add(body, BorderLayout.CENTER);
        return panel;
    }

    /** Keep the original controls, listeners and dialog parent in a reusable panel. */
    static JPanel decorateWorkflow(JPanel root, JButton gate, String section, String title, String subtitle) {
        BorderLayout layout = (BorderLayout) root.getLayout();
        JPanel form = (JPanel) layout.getLayoutComponent(BorderLayout.NORTH);
        Component results = layout.getLayoutComponent(BorderLayout.CENTER);
        JPanel actions = (JPanel) layout.getLayoutComponent(BorderLayout.SOUTH);
        root.removeAll();
        root.setLayout(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(24, 26, 22, 26));
        root.setBackground(BACKGROUND);
        form.setOpaque(false);
        // Every original input panel consists of label/control pairs.
        Component[] fields = form.getComponents(); form.removeAll(); form.setLayout(new GridBagLayout());
        for (int i = 0; i < fields.length; i += 2) {
            JLabel caption = (JLabel) fields[i]; Component field = fields[i + 1];
            caption.setLabelFor(field); caption.setFont(caption.getFont().deriveFont(Font.BOLD, 13f));
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0; c.gridy = i / 2; c.anchor = GridBagConstraints.WEST; c.insets = new Insets(5, 0, 5, 12);
            form.add(caption, c);
            c = new GridBagConstraints(); c.gridx = 1; c.gridy = i / 2; c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(5, 0, 5, 0);
            field.setPreferredSize(new Dimension(140, Math.max(35, field.getPreferredSize().height)));
            form.add(field, c);
        }
        JPanel formTop = new JPanel(new BorderLayout()); formTop.setOpaque(false); formTop.add(form, BorderLayout.NORTH);
        JScrollPane formScroll = new JScrollPane(formTop); formScroll.setBorder(null);
        formScroll.setOpaque(false); formScroll.getViewport().setOpaque(false);
        formScroll.getVerticalScrollBar().setUnitIncrement(16);
        if (results instanceof JScrollPane scroll && scroll.getViewport().getView() instanceof JTextArea area) {
            area.setBackground(new Color(0xF8FAFC)); area.setForeground(INK);
            area.setFont(area.getFont().deriveFont(14f)); area.setMargin(new Insets(14,14,14,14));
            area.setCaretPosition(0);
            scroll.setBorder(BorderFactory.createLineBorder(LINE, 1, true));
        }
        JPanel columns = new JPanel(new GridBagLayout()); columns.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx=0; c.gridy=0; c.weightx=.6; c.weighty=1; c.fill=GridBagConstraints.BOTH; c.insets=new Insets(0,0,0,14);
        JPanel formCard = card("Operation details", formScroll); formCard.setPreferredSize(new Dimension(430, 400));
        columns.add(formCard,c);
        c = new GridBagConstraints(); c.gridx=1; c.gridy=0; c.weightx=.4; c.weighty=1; c.fill=GridBagConstraints.BOTH;
        JPanel resultCard = card("Result & status", results); resultCard.setPreferredSize(new Dimension(260,400)); columns.add(resultCard,c);
        actions.setOpaque(false);
        Component[] buttons=actions.getComponents();
        for (Component component:buttons) if(component instanceof JButton button) button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        gate.setBackground(ACCENT); gate.setForeground(Color.WHITE);
        JLabel status = label("Ready", 12, true, MUTED);
        JProgressBar progress = new JProgressBar(); progress.setIndeterminate(false); progress.setVisible(false); progress.setPreferredSize(new Dimension(80, 8));
        JPanel indicator = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); indicator.setOpaque(false); indicator.add(status); indicator.add(progress);
        gate.addPropertyChangeListener("enabled", e -> {
            boolean busy = !gate.isEnabled();
            status.setText(busy ? "Operation in progress…" : "Ready");
            status.setForeground(busy ? ACCENT : MUTED);
            progress.setIndeterminate(busy); progress.setVisible(busy);
            root.putClientProperty(BUSY, busy);
        });
        root.putClientProperty(BUSY, false);
        root.putClientProperty("firstInput", fields.length > 1 ? fields[1] : null);
        JPanel footer = new JPanel(new BorderLayout()); footer.setOpaque(false);
        footer.add(indicator, BorderLayout.WEST); footer.add(actions, BorderLayout.EAST);
        root.add(heading(section, title, subtitle), BorderLayout.NORTH);
        root.add(columns, BorderLayout.CENTER); root.add(footer, BorderLayout.SOUTH);
        return root;
    }
}
