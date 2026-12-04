package org.example.equipmentlending.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** The single staff application window. Pages are created on first use. */
public class StaffDashboard {
    private enum Page {
        HOME("Dashboard", "OVERVIEW", "", 0, null),
        REGISTER("Register Loan", "LOANS", "Create a new equipment loan", 1, StaffLoanRegistrationWindow::createPanel),
        RETURN("Return Equipment", "LOANS", "Record a return and condition", 2, StaffLoanReturnWindow::createPanel),
        LOSS("Report Loss", "EQUIPMENT", "Record lost equipment", 3, StaffLoanLossWindow::createPanel),
        REPAIR("Declare Repair", "EQUIPMENT", "Mark equipment as repaired", 4, StaffItemRepairWindow::createPanel),
        PAYMENT("Record Payment", "FINANCE", "Record a received payment", 5, StaffPaymentWindow::createPanel),
        INVOICES("Manage Invoices", "FINANCE", "Create, view and send invoices", 6, StaffInvoiceWindow::createPanel);
        final String title, category, description;
        final int icon;
        final Supplier<JPanel> factory;
        Page(String title, String category, String description, int icon, Supplier<JPanel> factory) {
            this.title=title; this.category=category; this.description=description; this.icon=icon; this.factory=factory;
        }
    }
    private final JFrame window = new JFrame("Equipment Lending — Staff Workspace");
    private final CardLayout layout = new CardLayout();
    private final JPanel workspace = new JPanel(layout);
    private final Map<Page,JPanel> pages = new EnumMap<>(Page.class);
    private final Map<Page,JButton> navigation = new EnumMap<>(Page.class);
    private Page current = Page.HOME;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { StaffUiTheme.install(); new StaffDashboard().open(); });
    }

    private void open() {
        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar(), BorderLayout.WEST);
        root.add(workspace, BorderLayout.CENTER);
        window.setContentPane(root);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (busy()) {
                    JOptionPane.showMessageDialog(window, "Wait for the current operation to finish before closing.");
                } else window.dispose();
            }
        });
        showPage(Page.HOME);
        Rectangle available = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setMinimumSize(new Dimension(Math.min(1020, available.width), Math.min(600, available.height)));
        window.setSize(Math.min(1260, available.width), Math.min(800, available.height));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private JPanel sidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0,22));
        sidebar.setBackground(StaffUiTheme.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(230, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(24,14,20,14));
        JPanel brand = new JPanel(new GridLayout(0,1,0,3)); brand.setOpaque(false);
        brand.setBorder(BorderFactory.createEmptyBorder(0,10,0,0));
        brand.add(StaffUiTheme.label("Equipment", 23,true,Color.WHITE));
        brand.add(StaffUiTheme.label("Lending", 23,true,new Color(0x5EEAD4)));
        brand.add(Box.createVerticalStrut(10));
        brand.add(StaffUiTheme.label("STAFF WORKSPACE",11,true,StaffUiTheme.SIDEBAR_TEXT));
        sidebar.add(brand,BorderLayout.NORTH);
        JPanel menu = new JPanel(); menu.setOpaque(false); menu.setLayout(new BoxLayout(menu,BoxLayout.Y_AXIS));
        String group = "";
        for (Page page:Page.values()) {
            if (!group.equals(page.category)) {
                group=page.category;
                if(page!=Page.HOME) menu.add(Box.createVerticalStrut(13));
                JLabel groupLabel=StaffUiTheme.label(group,10,true,new Color(0x9AAFC2));
                groupLabel.setBorder(BorderFactory.createEmptyBorder(0,10,6,0)); groupLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
                menu.add(groupLabel);
            }
            JButton button=new JButton(page.title,StaffUiTheme.icon(page.icon,StaffUiTheme.SIDEBAR_TEXT,19));
            button.setFont(button.getFont().deriveFont(14f)); button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setIconTextGap(10); button.setMargin(new Insets(10,11,10,8));
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE,40)); button.setPreferredSize(new Dimension(202,40));
            button.setAlignmentX(Component.LEFT_ALIGNMENT); button.setBorderPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> showPage(page)); navigation.put(page,button); menu.add(button); menu.add(Box.createVerticalStrut(3));
        }
        JScrollPane menuScroll = new JScrollPane(menu); menuScroll.setBorder(null); menuScroll.setOpaque(false); menuScroll.getViewport().setOpaque(false);
        menuScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.getVerticalScrollBar().setUnitIncrement(16); sidebar.add(menuScroll,BorderLayout.CENTER);
        JPanel bottom = new JPanel(new GridLayout(0,1,0,5)); bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0,10,0,0));
        bottom.add(StaffUiTheme.label("Staff workspace",14,true,Color.WHITE));
        bottom.add(StaffUiTheme.label("Equipment management",11,false,StaffUiTheme.SIDEBAR_TEXT));
        sidebar.add(bottom,BorderLayout.SOUTH);
        return sidebar;
    }

    private boolean busy() {
        JPanel page=pages.get(current);
        return page!=null && Boolean.TRUE.equals(page.getClientProperty(StaffUiTheme.BUSY));
    }

    private void updateNavigation() {
        boolean busy=busy();
        for(var entry:navigation.entrySet()) {
            JButton button=entry.getValue(); boolean selected=entry.getKey()==current;
            button.setBackground(selected?StaffUiTheme.ACCENT:StaffUiTheme.SIDEBAR);
            button.setForeground(selected?Color.WHITE:StaffUiTheme.SIDEBAR_TEXT);
            button.setIcon(StaffUiTheme.icon(entry.getKey().icon,selected?Color.WHITE:StaffUiTheme.SIDEBAR_TEXT,19));
            button.setEnabled(!busy);
        }
    }

    private void showPage(Page page) {
        if(busy()) return;
        JPanel panel=pages.get(page);
        if(panel==null) {
            panel=page==Page.HOME?overview():page.factory.get();
            panel.addPropertyChangeListener(StaffUiTheme.BUSY,e -> updateNavigation());
            pages.put(page,panel); workspace.add(panel,page.name());
        }
        current=page; layout.show(workspace,page.name()); updateNavigation();
        workspace.revalidate(); workspace.repaint();
        if (panel.getClientProperty("firstInput") instanceof Component input) {
            SwingUtilities.invokeLater(input::requestFocusInWindow);
        }
    }

    private JPanel overview() {
        JPanel root=new JPanel(new BorderLayout(0,20));
        root.setBorder(BorderFactory.createEmptyBorder(26,26,22,26));
        root.add(StaffUiTheme.heading("OVERVIEW", "Operations dashboard", "Manage equipment circulation and financial operations."),BorderLayout.NORTH);
        JPanel modules=new JPanel(new GridLayout(3,2,14,14)); modules.setOpaque(false);
        for(Page page:Page.values()) if(page!=Page.HOME) {
            modules.add(StaffUiTheme.navigationCard(page.icon,page.category,page.title,page.description,()->showPage(page)));
        }
        JScrollPane scroll=new JScrollPane(modules); scroll.setBorder(null); scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16); root.add(scroll,BorderLayout.CENTER);
        root.add(StaffUiTheme.label("6 WORKFLOWS  /  EQUIPMENT LENDING SYSTEM",11,true,StaffUiTheme.MUTED),BorderLayout.SOUTH);
        return root;
    }
}
