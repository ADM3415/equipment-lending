package org.example.equipmentlending.ui;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.FlatDarkLaf;
import org.example.equipmentlending.repository.JdbcStaffReadRepository.Kind;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

/** Shared presentation settings; no business or database logic. */
final class StaffUiTheme {
    static Color BACKGROUND = new Color(0xF1F5F9);
    static Color SURFACE = Color.WHITE;
    static Color INK = new Color(0x14283D);
    static Color MUTED = new Color(0x53677B);
    static Color RESULT_BACKGROUND = new Color(0xF8FAFC);
    static Color HIGHLIGHT = new Color(0x087D78);
    static boolean dark;
    static final Color ACCENT = new Color(0x087D78);
    static Color LINE = new Color(0xD9E3EB);
    static final Color SIDEBAR = new Color(0x14283D);
    static final Color SIDEBAR_TEXT = new Color(0xD2DEEA);
    static final String BUSY = "workflowBusy";
    private static boolean installed;
    private StaffUiTheme() { }

    static void install() {
        if (installed) return;
        try { dark = java.util.prefs.Preferences.userNodeForPackage(StaffUiTheme.class).getBoolean("darkMode", false); }
        catch (SecurityException | IllegalStateException ignored) { dark = false; }
        updatePalette();
        applyLook();
        installed = true;
    }

    private static void applyLook() {
        if(dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("TextField.margin", new Insets(4, 8, 4, 8));
        UIManager.put("Button.margin", new Insets(4, 10, 4, 10));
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
        c.gridy = 0; c.insets = new Insets(0, 0, 4, 0);
        panel.add(label(section, 12, true, HIGHLIGHT), c);
        c.gridy++; c.insets = new Insets(0, 0, 5, 0);
        panel.add(label(title, 27, true, INK), c);
        c.gridy++; c.insets = new Insets(0, 0, 0, 0);
        panel.add(label(subtitle, 13, false, MUTED), c);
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
                g.setColor(color.equals(new Color(0x53677B)) || color.equals(new Color(0xA8B9CB)) ? MUTED : (color.equals(new Color(0x087D78)) || color.equals(new Color(0x5EEAD4))) && size==26 ? HIGHLIGHT : color); g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (kind) {
                    case 0 -> { for (int i=0;i<2;i++) for(int j=0;j<2;j++) g.drawRoundRect(3+10*i,3+10*j,7,7,2,2); }
                    case 1 -> { g.drawRoundRect(3,3,18,18,3,3); g.drawLine(7,12,17,12); g.drawLine(12,7,12,17); }
                    case 2 -> { g.drawLine(4,9,10,3); g.drawLine(4,9,10,15); g.drawLine(4,9,15,9); g.drawArc(10,9,11,11,-90,180); g.drawLine(15,20,6,20); }
                    case 3 -> { g.drawPolygon(new int[]{12,22,2},new int[]{2,21,21},3); g.drawLine(12,8,12,14); g.fillOval(11,17,2,2); }
                    case 4 -> { g.drawOval(3,3,18,18); g.drawLine(7,12,11,16); g.drawLine(11,16,17,8); }
                    case 5 -> { g.drawRoundRect(2,5,20,14,3,3); g.drawLine(2,10,22,10); g.drawLine(6,15,10,15); }
                    case 6 -> { g.drawRoundRect(5,2,14,20,2,2); g.drawLine(8,7,16,7); g.drawLine(8,12,16,12); g.drawLine(8,17,13,17); }
                    case 9 -> { g.drawOval(3,3,13,13); g.drawLine(14,14,21,21); }
                    case 10 -> { g.drawOval(5,5,14,14); g.drawOval(9,9,6,6); for(int i=0;i<8;i++){ double a=i*Math.PI/4; g.drawLine((int)Math.round(12+7*Math.cos(a)),(int)Math.round(12+7*Math.sin(a)),(int)Math.round(12+10*Math.cos(a)),(int)Math.round(12+10*Math.sin(a))); } }
                    case 8 -> { g.drawRoundRect(3,4,18,16,2,2); g.drawLine(3,9,21,9); g.drawLine(9,9,9,20); g.drawLine(3,14,21,14); }
                    default -> { g.drawLine(5,12,19,12); g.drawLine(14,7,19,12); g.drawLine(14,17,19,12); }
                }
                g.dispose();
            }
        };
    }

    static JButton navigationCard(int kind, String category, String title, String description, Runnable action) {
        JButton button = new JButton();
        button.setLayout(new BorderLayout(12, 0));
        button.setBackground(SURFACE); button.setForeground(INK);
        button.setMargin(new Insets(5, 12, 5, 12));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JLabel symbol = new JLabel(icon(kind, HIGHLIGHT, 26)); symbol.setHorizontalAlignment(SwingConstants.LEFT);
        
        JLabel arrow = new JLabel(icon(7, MUTED, 18));
        JPanel words = new JPanel(new GridBagLayout()); words.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints(); c.gridx=0; c.weightx=1; c.fill=GridBagConstraints.HORIZONTAL;
        c.gridy=0; c.insets=new Insets(0,0,2,0); words.add(label(category, 10, true, HIGHLIGHT),c);
        c.gridy++; words.add(label(title, 16, true, INK),c);
        c.gridy++; c.insets=new Insets(0,0,0,0); words.add(label(description, 12, false, MUTED),c);
        button.add(symbol, BorderLayout.WEST); button.add(arrow, BorderLayout.EAST); button.add(words, BorderLayout.CENTER);
        button.setPreferredSize(new Dimension(260, Math.max(76, button.getLayout().preferredLayoutSize(button).height + 2)));
        button.setToolTipText(description);
        button.getAccessibleContext().setAccessibleName(title);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static JPanel card(String title, Component body) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(SURFACE); panel.setBorder(cardBorder(12));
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
        root.setLayout(new BorderLayout(0, 10));
        root.setBorder(BorderFactory.createEmptyBorder(14, 20, 10, 20));
        root.setBackground(BACKGROUND);
        form.setOpaque(false);
        // Every original input panel consists of label/control pairs.
        Component[] fields = form.getComponents(); form.removeAll(); form.setLayout(new GridBagLayout());
        for (int i = 0; i < fields.length; i += 2) {
            JLabel caption = (JLabel) fields[i]; Component field = fields[i + 1];
            caption.setLabelFor(field);
            if (field instanceof JTextField textField) textField.putClientProperty("recordField",caption.getText()); caption.setFont(caption.getFont().deriveFont(Font.BOLD, 13f));
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0; c.gridy = i / 2; c.anchor = GridBagConstraints.WEST; c.insets = new Insets(2, 0, 2, 8);
            form.add(caption, c);
            c = new GridBagConstraints(); c.gridx = 1; c.gridy = i / 2; c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(2, 0, 2, 0);
            field.setPreferredSize(new Dimension(140, Math.max(28, field.getPreferredSize().height)));
            Component display = field;
            if (field instanceof JTextField text) {
                String label = caption.getText().toLowerCase(java.util.Locale.ROOT);
                Kind kind = label.contains("student id") ? Kind.STUDENT : label.contains("staff id") ? Kind.STAFF
                        : label.contains("item id") ? (title.equals("Declare a repair") ? Kind.REPAIR_ITEM : Kind.AVAILABLE_ITEM)
                        : label.contains("charge id") ? (title.equals("Manage invoices") ? Kind.CHARGE : Kind.UNPAID_CHARGE)
                        : label.equals("loan id:") && !title.equals("Register a loan") ? Kind.ACTIVE_LOAN : null;
                if (label.contains("date (")) { display = StaffFieldTools.date(text); caption.setToolTipText(caption.getText()); caption.setText(caption.getText().replace(" (YYYY-MM-DD)", "")); }
                else if (label.equals("returner id:")) {
                    JComboBox<?> types = (JComboBox<?>) fields[3];
                    display = StaffFieldTools.searchable(text, () -> switch(String.valueOf(types.getSelectedItem())) {
                        case "STAFF" -> Kind.STAFF; case "TEACHER" -> Kind.TEACHER; default -> Kind.ALL_STUDENTS;
                    });
                } else if (kind != null) display = StaffFieldTools.searchable(text, () -> kind);
            }
            if (field instanceof JTextArea description) {
                JScrollPane descriptionScroll = new JScrollPane(description);
                cleanScroll(descriptionScroll,false);
                descriptionScroll.putClientProperty("staffDescriptionScroll", true);
                styleDescription(descriptionScroll);
                descriptionScroll.setPreferredSize(new Dimension(210, 76));
                display = descriptionScroll;
            }
            display.setPreferredSize(new Dimension(210,Math.max(28,display.getPreferredSize().height)));
            form.add(display, c);
        }
        JPanel formTop = new JPanel(new BorderLayout()); formTop.setOpaque(false); formTop.add(form, BorderLayout.NORTH);
        if (results instanceof JScrollPane scroll && scroll.getViewport().getView() instanceof JTextArea area) {
            area.setBackground(RESULT_BACKGROUND); area.setForeground(INK);
            area.setFont(area.getFont().deriveFont(14f)); area.setMargin(new Insets(14,14,14,14));
            area.setCaretPosition(0);
            cleanScroll(scroll,false);
            scroll.putClientProperty("staffResultScroll",true);
            scroll.setBorder(BorderFactory.createLineBorder(LINE, 1, true));
        }
        JPanel columns = new ResponsiveColumns(); columns.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx=0; c.gridy=0; c.weightx=.6; c.weighty=1; c.fill=GridBagConstraints.BOTH; c.insets=new Insets(0,0,0,14);
        JPanel formCard = card("Operation details", formTop); formCard.setPreferredSize(new Dimension(430, form.getPreferredSize().height+48));
        columns.add(formCard,c);
        c = new GridBagConstraints(); c.gridx=1; c.gridy=0; c.weightx=.4; c.weighty=1; c.fill=GridBagConstraints.BOTH;
        JPanel resultBody = new JPanel(new BorderLayout(0,10)); resultBody.setOpaque(false);
        JLabel feedbackLabel = label("Information",14,true,MUTED);
        resultBody.add(feedbackLabel,BorderLayout.NORTH); resultBody.add(results,BorderLayout.CENTER);
        if (results instanceof JScrollPane sc && sc.getViewport().getView() instanceof JTextArea area) {
            area.putClientProperty("feedbackLabel",feedbackLabel); updateFeedback(area);
        }
        JPanel resultCard = card("Result & status", resultBody); resultCard.setPreferredSize(new Dimension(260,220)); columns.add(resultCard,c);
        actions.setOpaque(false);
        if (results instanceof JScrollPane sc && sc.getViewport().getView() instanceof JTextArea area) {
            String initialMessage = area.getText();
            JButton reset = new JButton("Reset form");
            reset.addActionListener(e -> {
                if (!gate.isEnabled()) return;
                if (JOptionPane.showConfirmDialog(root, "Clear this form and its displayed result? This does not undo recorded operations.", "Reset form", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                for (int i=0; i<fields.length; i+=2) {
                    String name = ((JLabel) fields[i]).getText().toLowerCase(java.util.Locale.ROOT);
                    if (fields[i+1] instanceof JTextField original && original.getClientProperty("recordField") instanceof String originalLabel) name = originalLabel.toLowerCase(java.util.Locale.ROOT);
                    Component control = fields[i+1];
                    if (control instanceof JTextField text) text.setText(name.contains("date (") ? java.time.LocalDate.now().toString() : "");
                    else if (control instanceof JTextArea text) text.setText("");
                    else if (control instanceof JComboBox<?> combo && combo.getItemCount()>0) combo.setSelectedIndex(0);
                }
                feedback(area, Feedback.INFO, initialMessage);
                if (fields.length>1) fields[1].requestFocusInWindow();
            });
            gate.addPropertyChangeListener("enabled", e -> reset.setEnabled(gate.isEnabled()));
            actions.add(reset,0);
        }
        Component[] buttons=actions.getComponents();
        for (Component component:buttons) if(component instanceof JButton button) button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        gate.setBackground(ACCENT); gate.setForeground(Color.WHITE);
        JLabel status = label("Ready", 12, true, MUTED);
        JProgressBar progress = new JProgressBar(); progress.setIndeterminate(false); progress.setVisible(false); progress.setPreferredSize(new Dimension(80, 8));
        JPanel indicator = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); indicator.setOpaque(false); indicator.add(status); indicator.add(progress);
        gate.addPropertyChangeListener("enabled", e -> {
            boolean busy = !gate.isEnabled();
            status.setText(busy ? "Operation in progress…" : "Ready");
            status.setForeground(busy ? HIGHLIGHT : MUTED);
            progress.setIndeterminate(busy); progress.setVisible(busy);
            root.putClientProperty(BUSY, busy);
        });
        root.putClientProperty(BUSY, false);
        root.putClientProperty("firstInput", fields.length > 1 ? fields[1] : null);
        JPanel footer = new JPanel(new BorderLayout()); footer.setOpaque(false);
        footer.add(indicator, BorderLayout.WEST); footer.add(actions, BorderLayout.EAST);
        root.add(heading(section, title, subtitle), BorderLayout.NORTH);
        JScrollPane contentScroll = new JScrollPane(columns);
        cleanScroll(contentScroll, false);
        contentScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        contentScroll.getVerticalScrollBar().setUnitIncrement(18);
        contentScroll.getViewport().addComponentListener(new ComponentAdapter() {
            boolean stacked;
            public void componentResized(ComponentEvent e) {
                boolean next=contentScroll.getViewport().getWidth()<690;
                if(next==stacked) return; stacked=next;
                columns.removeAll(); GridBagConstraints a=new GridBagConstraints();
                a.gridx=0;a.gridy=0;a.weightx=next?1:.6;a.weighty=next?0:1;a.fill=GridBagConstraints.BOTH;
                a.insets=next?new Insets(0,0,12,0):new Insets(0,0,0,14);
                formCard.setPreferredSize(new Dimension(430,next?Math.max(180,form.getPreferredSize().height+48):form.getPreferredSize().height+48));columns.add(formCard,a);
                a=new GridBagConstraints();a.gridx=next?0:1;a.gridy=next?1:0;a.weightx=next?1:.4;a.weighty=1;a.fill=GridBagConstraints.BOTH;
                resultCard.setPreferredSize(new Dimension(260,220));columns.add(resultCard,a);
                columns.revalidate();columns.repaint();
            }
        });
        root.add(contentScroll, BorderLayout.CENTER); root.add(footer, BorderLayout.SOUTH);
        return root;
    }
    /** Explicit empty borders survive look-and-feel replacement. */
    static boolean prefill(Container root, String label, String id) {
        for (Component c:root.getComponents()) {
            if(c instanceof JTextField field && label.equals(field.getClientProperty("recordField"))) {
                field.setText(id); return true;
            }
            if(c instanceof Container child && prefill(child,label,id)) return true;
        }
        return false;
    }
    static void cleanScroll(JScrollPane scroll, boolean sidebar) {
        scroll.putClientProperty("staffCleanScroll", sidebar ? "sidebar" : "content");
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUI(new SlimScrollBarUI(sidebar));
        scroll.getHorizontalScrollBar().setUI(new SlimScrollBarUI(sidebar));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
    }

    private static void styleDescription(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(LINE, 1, true));
        scroll.setOpaque(true);
        scroll.setBackground(RESULT_BACKGROUND);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(RESULT_BACKGROUND);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        if (scroll.getViewport().getView() instanceof JTextArea area) {
            area.setOpaque(true);
            area.setBackground(RESULT_BACKGROUND);
            area.setForeground(INK);
            area.setCaretColor(INK);
            area.setMargin(new Insets(6, 8, 6, 8));
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
        }
    }

    private static final class SlimScrollBarUI extends BasicScrollBarUI {
        private final boolean sidebar;
        SlimScrollBarUI(boolean sidebar) { this.sidebar = sidebar; }
        @Override protected void configureScrollBarColors() { }
        @Override public Dimension getPreferredSize(JComponent c) {
            return scrollbar.getOrientation() == JScrollBar.VERTICAL
                    ? new Dimension(7, 48) : new Dimension(48, 7);
        }
        private JButton zeroButton() {
            JButton button = new JButton();
            Dimension zero = new Dimension(0, 0);
            button.setPreferredSize(zero); button.setMinimumSize(zero); button.setMaximumSize(zero);
            button.setFocusable(false); return button;
        }
        @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(sidebar ? SIDEBAR : BACKGROUND); g.fillRect(r.x,r.y,r.width,r.height);
        }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D copy=(Graphics2D)g.create();
            copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            copy.setColor(sidebar ? new Color(isThumbRollover()?0x71889C:0x415970)
                    : new Color(dark ? (isThumbRollover()?0x8A9CB0:0x50657A) : (isThumbRollover()?0x94A3B8:0xBAC8D6)));
            copy.fillRoundRect(r.x+2,r.y+2,Math.max(1,r.width-4),Math.max(1,r.height-4),6,6);
            copy.dispose();
        }
    }
    private static final class ResponsiveColumns extends JPanel implements Scrollable {
        ResponsiveColumns(){super(new GridBagLayout());}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction){return 18;}
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction){return Math.max(18,r.height-18);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return getParent()!=null && getParent().getHeight()>=getPreferredSize().height;}
    }
    enum Feedback { INFO, SUCCESS, WARNING, ERROR, BUSY }
    static void feedback(JTextArea area, Feedback state, String message) {
        area.putClientProperty("feedback",state); area.setText(message); area.setCaretPosition(0); updateFeedback(area);
    }
    private static void updateFeedback(JTextArea area) {
        if (!(area.getClientProperty("feedbackLabel") instanceof JLabel label)) return;
        Feedback state=area.getClientProperty("feedback") instanceof Feedback f?f:Feedback.INFO;
        label.setText(switch(state){case INFO->"Information";case SUCCESS->"Completed";case WARNING->"Attention required";case ERROR->"Unable to complete";case BUSY->"In progress…";});
        label.setForeground(switch(state){case INFO->MUTED;case SUCCESS->new Color(dark?0x6EE7B7:0x147A48);case WARNING->new Color(dark?0xFCD34D:0x946100);case ERROR->new Color(dark?0xFCA5A5:0xB42318);case BUSY->HIGHLIGHT;});
    }
    static void toggle(JFrame window) {
        Color[] old={BACKGROUND,SURFACE,INK,MUTED,LINE,RESULT_BACKGROUND,HIGHLIGHT};
        dark=!dark;
        updatePalette();
        try { java.util.prefs.Preferences.userNodeForPackage(StaffUiTheme.class).putBoolean("darkMode", dark); }
        catch (SecurityException | IllegalStateException ignored) { /* session-only preference */ }
        applyLook(); SwingUtilities.updateComponentTreeUI(window); recolor(window,old); window.revalidate();window.repaint();
    }
    private static void updatePalette() {
        BACKGROUND=new Color(dark?0x111C2B:0xF1F5F9);SURFACE=new Color(dark?0x1D2B3D:0xFFFFFF);
        INK=new Color(dark?0xE8F0FA:0x14283D);MUTED=new Color(dark?0xA8B9CB:0x53677B);
        LINE=new Color(dark?0x35465B:0xD9E3EB);RESULT_BACKGROUND=new Color(dark?0x182436:0xF8FAFC);HIGHLIGHT=new Color(dark?0x5EEAD4:0x087D78);
    }
    private static void recolor(Component c,Color[] old) {
        Color bg=c.getBackground(),fg=c.getForeground();
        if(bg!=null && !(bg instanceof javax.swing.plaf.UIResource)) {
            if(bg.equals(old[0]))c.setBackground(BACKGROUND);else if(bg.equals(old[1]))c.setBackground(SURFACE);else if(bg.equals(old[5]))c.setBackground(RESULT_BACKGROUND);
        }
        if(fg!=null && !(fg instanceof javax.swing.plaf.UIResource) && !(c instanceof JComponent j && Boolean.TRUE.equals(j.getClientProperty("fixedColor")))) {
            if(fg.equals(old[2]))c.setForeground(INK);else if(fg.equals(old[3]))c.setForeground(MUTED);
            else if(fg.equals(old[6]))c.setForeground(HIGHLIGHT);
        }
        if(c instanceof JComponent j) {
            Border b=j.getBorder(); if(b!=null && !(b instanceof javax.swing.plaf.UIResource))j.setBorder(recolorBorder(b,old[4]));
        }
        if(c instanceof Container parent)for(Component child:parent.getComponents())recolor(child,old);
        if(c instanceof JScrollPane scroll && scroll.getClientProperty("staffCleanScroll") instanceof String role) {
            cleanScroll(scroll, "sidebar".equals(role));
            if(Boolean.TRUE.equals(scroll.getClientProperty("staffResultScroll"))) scroll.setBorder(BorderFactory.createLineBorder(LINE,1,true));
            if(Boolean.TRUE.equals(scroll.getClientProperty("staffDescriptionScroll"))) styleDescription(scroll);
        }
        if(c instanceof JTextArea area)updateFeedback(area);
    }
    private static Border recolorBorder(Border b,Color previousLine) {
        if(b==null)return null;
        if(b instanceof LineBorder line && line.getLineColor().equals(previousLine))return BorderFactory.createLineBorder(LINE,line.getThickness(),line.getRoundedCorners());
        if(b instanceof CompoundBorder compound)return BorderFactory.createCompoundBorder(recolorBorder(compound.getOutsideBorder(),previousLine),recolorBorder(compound.getInsideBorder(),previousLine));
        return b;
    }
}
