package org.example.equipmentlending.ui;

import com.formdev.flatlaf.FlatLightLaf;
import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

/** Shared presentation settings. Contains no business or database logic. */
final class StaffUiTheme {
    static final Color BACKGROUND = new Color(0xF1F5F9);
    static final Color SURFACE = Color.WHITE;
    static final Color INK = new Color(0x14283D);
    static final Color MUTED = new Color(0x53677B);
    static final Color ACCENT = new Color(0x087D78);
    static final Color LINE = new Color(0xD9E3EB);
    private static boolean installed;

    private StaffUiTheme() { }

    static void install() {
        if (installed) return;
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("TextField.margin", new Insets(8, 10, 8, 10));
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
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE, 1, true),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    static JPanel heading(String section, String title, String subtitle) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(label(section, 12, true, ACCENT));
        panel.add(Box.createVerticalStrut(7));
        panel.add(label(title, 28, true, INK));
        panel.add(Box.createVerticalStrut(6));
        panel.add(label(subtitle, 14, false, MUTED));
        return panel;
    }

    static JButton navigationCard(String number, String title, String description,
                                  Runnable action) {
        JButton button = new JButton("<html><div style='color:#087D78;font-size:11pt;'>"
                + number + "</div><div style='font-size:16pt;font-weight:bold;color:#14283D;'>"
                + title + "</div><div style='font-size:10pt;color:#53677B;'>"
                + description + "</div></html>");
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBackground(SURFACE);
        button.setForeground(INK);
        button.setMargin(new Insets(16, 20, 16, 20));
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.getAccessibleContext().setAccessibleName(title);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static JPanel card(String title, Component body) {
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.setBackground(SURFACE);
        panel.setBorder(cardBorder(20));
        panel.add(label(title, 16, true, INK), BorderLayout.NORTH);
        panel.add(body, BorderLayout.CENTER);
        return panel;
    }

    /** Rearrange the original components, preserving their listeners and state. */
    static void decorateWorkflow(JFrame frame, String section, String title, String subtitle) {
        Container original = frame.getContentPane();
        BorderLayout layout = (BorderLayout) original.getLayout();
        JPanel form = (JPanel) layout.getLayoutComponent(BorderLayout.NORTH);
        Component results = layout.getLayoutComponent(BorderLayout.CENTER);
        JPanel actions = (JPanel) layout.getLayoutComponent(BorderLayout.SOUTH);
        original.removeAll();

        form.setOpaque(false);
        // Keep the original label/control pairs but use consistent field heights.
        if (form.getLayout() instanceof GridLayout) {
            Component[] fields = form.getComponents();
            form.removeAll();
            form.setLayout(new GridBagLayout());
            for (int i = 0; i < fields.length; i += 2) {
                JLabel caption = (JLabel) fields[i];
                Component field = fields[i + 1];
                caption.setLabelFor(field);
                caption.setFont(caption.getFont().deriveFont(Font.BOLD, 13f));
                GridBagConstraints c = new GridBagConstraints();
                c.gridx = 0; c.gridy = i / 2; c.anchor = GridBagConstraints.WEST;
                c.insets = new Insets(5, 0, 5, 12);
                form.add(caption, c);
                c = new GridBagConstraints();
                c.gridx = 1; c.gridy = i / 2; c.weightx = 1;
                c.fill = GridBagConstraints.HORIZONTAL;
                c.insets = new Insets(5, 0, 5, 0);
                Dimension preferred = field.getPreferredSize();
                field.setPreferredSize(new Dimension(Math.max(120, preferred.width),
                        Math.max(36, preferred.height)));
                form.add(field, c);
            }
        }
        JPanel formTop = new JPanel(new BorderLayout());
        formTop.setOpaque(false);
        formTop.add(form, BorderLayout.NORTH);

        if (results instanceof JScrollPane scroll
                && scroll.getViewport().getView() instanceof JTextArea area) {
            area.setBackground(new Color(0xF8FAFC));
            area.setForeground(INK);
            area.setFont(area.getFont().deriveFont(14f));
            area.setMargin(new Insets(14, 14, 14, 14));
            scroll.setBorder(BorderFactory.createLineBorder(LINE, 1, true));
        }

        JPanel columns = new JPanel(new GridBagLayout());
        columns.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.weightx = .57; c.weighty = 1;
        c.fill = GridBagConstraints.BOTH; c.insets = new Insets(0, 0, 0, 14);
        columns.add(card("Operation details", formTop), c);
        c = new GridBagConstraints();
        c.gridx = 1; c.gridy = 0; c.weightx = .43; c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        JPanel resultCard = card("Result & status", results);
        resultCard.setPreferredSize(new Dimension(325, 230));
        columns.add(resultCard, c);

        actions.setOpaque(false);
        Component[] buttons = actions.getComponents();
        for (Component component : buttons) {
            if (component instanceof JButton button) {
                button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        }
        if (buttons.length > 0 && buttons[buttons.length - 1] instanceof JButton primary) {
            primary.setBackground(ACCENT);
            primary.setForeground(Color.WHITE);
        }
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(label("STAFF WORKSPACE  /  " + section, 11, true, MUTED), BorderLayout.WEST);
        footer.add(actions, BorderLayout.EAST);
        JPanel root = new JPanel(new BorderLayout(0, 20));
        root.setBorder(BorderFactory.createEmptyBorder(24, 26, 24, 26));
        root.add(heading(section, title, subtitle), BorderLayout.NORTH);
        root.add(columns, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        frame.setContentPane(root);
        frame.pack();
        Dimension packed = frame.getSize();
        frame.setMinimumSize(new Dimension(Math.max(850, packed.width), Math.max(500, packed.height)));
        frame.setSize(Math.max(1000, packed.width), Math.max(640, packed.height));
    }
}
