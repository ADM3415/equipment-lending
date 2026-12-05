package org.example.equipmentlending.ui;

import javax.swing.*;
import org.example.equipmentlending.repository.JdbcStaffReadRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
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
        INVOICES("Manage Invoices", "FINANCE", "Create, view and send invoices", 6, StaffInvoiceWindow::createPanel),
        RECORDS("Browse Records", "RECORDS", "Consult equipment and loan history", 8, null),
        MANAGE("Manage Records", "RECORDS", "Add and edit master records", 8, StaffManageRecordsPanel::new);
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
    private JButton themeButton, refreshButton;
    private JLabel[] countLabels;
    private JLabel countStatus;
    private boolean countsLoading, refreshQueued;
    private Page current = Page.HOME;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            StaffUiTheme.install();
            Runnable launch = () -> new StaffDashboard().open();
            if (java.util.Arrays.asList(args).contains("--setup") || !org.example.equipmentlending.setup.SetupConfig.configured()) {
                org.example.equipmentlending.setup.SetupWizard.open(launch);
            } else launch.run();
        });
    }

    private void open() {
        org.example.equipmentlending.setup.AppBrand.apply(window);
        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar(), BorderLayout.WEST);
        root.add(workspace, BorderLayout.CENTER);
        window.setContentPane(root);
        bind("ctrl F","globalSearch",this::globalSearch);
        bind("ctrl 0","home",()->showPage(Page.HOME));
        bind("ctrl 1","registration",()->showPage(Page.REGISTER));
        bind("ctrl 2","return",()->showPage(Page.RETURN));
        bind("ctrl 3","records",()->showPage(Page.RECORDS));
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
        window.setMinimumSize(new Dimension(Math.min(1000, available.width), Math.min(650, available.height)));
        window.setSize(Math.min(1260, available.width), Math.min(800, available.height));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private JPanel sidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0,8));
        sidebar.setBackground(StaffUiTheme.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(218, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(12,10,10,10));
        JPanel brand = new JPanel(); brand.setLayout(new BoxLayout(brand,BoxLayout.Y_AXIS)); brand.setOpaque(false);
        brand.setBorder(BorderFactory.createEmptyBorder(0,10,0,0));
        brand.add(StaffUiTheme.label("Equipment", 20,true,Color.WHITE));
        JLabel brandAccent=StaffUiTheme.label("Lending", 20,true,new Color(0x5EEAD4)); brandAccent.putClientProperty("fixedColor",true); brand.add(brandAccent);
        brand.add(Box.createVerticalStrut(2));
        JButton global=new JButton("Search all  (Ctrl+F)", StaffUiTheme.icon(9,StaffUiTheme.SIDEBAR_TEXT,17));global.setBackground(StaffUiTheme.SIDEBAR);global.setForeground(StaffUiTheme.SIDEBAR_TEXT);global.setHorizontalAlignment(SwingConstants.LEFT);global.setAlignmentX(Component.LEFT_ALIGNMENT);global.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));global.addActionListener(e->globalSearch());brand.add(Box.createVerticalStrut(5));brand.add(global);
        sidebar.add(brand,BorderLayout.NORTH);
        JPanel menu = new JPanel(); menu.setOpaque(false); menu.setLayout(new BoxLayout(menu,BoxLayout.Y_AXIS));
        String group = "";
        for (Page page:Page.values()) {
            if (!group.equals(page.category)) {
                group=page.category;
                if(page!=Page.HOME) menu.add(Box.createVerticalStrut(3));
                JLabel groupLabel=StaffUiTheme.label(group,10,true,new Color(0x9AAFC2));
                groupLabel.setBorder(BorderFactory.createEmptyBorder(0,10,0,0)); groupLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
                menu.add(groupLabel);
            }
            JButton button=new JButton(page.title,StaffUiTheme.icon(page.icon,StaffUiTheme.SIDEBAR_TEXT,19));
            button.setFont(button.getFont().deriveFont(13f)); button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setIconTextGap(10); button.setMargin(new Insets(2,9,2,6));
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE,29)); button.setPreferredSize(new Dimension(198,29));
            button.setAlignmentX(Component.LEFT_ALIGNMENT); button.setBorderPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> showPage(page)); navigation.put(page,button); menu.add(button); menu.add(Box.createVerticalStrut(1));
        }
        JScrollPane menuScroll = new JScrollPane(menu); StaffUiTheme.cleanScroll(menuScroll, true);
        menuScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.getVerticalScrollBar().setUnitIncrement(16); sidebar.add(menuScroll,BorderLayout.CENTER);
        JPanel bottom = new JPanel(); bottom.setLayout(new BoxLayout(bottom,BoxLayout.Y_AXIS)); bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0,10,0,0));
        themeButton=new JButton(StaffUiTheme.dark?"Light mode":"Dark mode"); themeButton.setBackground(StaffUiTheme.SIDEBAR);themeButton.setForeground(Color.WHITE);
        themeButton.addActionListener(e->{if(!busy()){StaffUiTheme.toggle(window);themeButton.setText(StaffUiTheme.dark?"Light mode":"Dark mode");updateNavigation();}});
        themeButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        themeButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        themeButton.setMargin(new Insets(3, 10, 3, 10));
        bottom.add(themeButton);
        bottom.add(Box.createVerticalStrut(4));
        bottom.add(StaffUiTheme.label("Staff workspace",11,true,StaffUiTheme.SIDEBAR_TEXT));
        
        sidebar.add(bottom,BorderLayout.SOUTH);
        return sidebar;
    }

    private boolean busy() {
        JPanel page=pages.get(current);
        return page!=null && Boolean.TRUE.equals(page.getClientProperty(StaffUiTheme.BUSY));
    }

    private void updateNavigation() {
        boolean busy=busy();
        if(themeButton!=null)themeButton.setEnabled(!busy);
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
            panel=page==Page.HOME?overview():page==Page.RECORDS?new StaffRecordsPanel(this::openRecordAction):page.factory.get();
            panel.addPropertyChangeListener(StaffUiTheme.BUSY,e -> updateNavigation());
            pages.put(page,panel); workspace.add(panel,page.name());
        }
        current=page; layout.show(workspace,page.name()); updateNavigation();
        if(page==Page.HOME) refreshCounts();
        if(panel instanceof StaffRecordsPanel records) records.onShown();
        if(panel instanceof StaffManageRecordsPanel manage) manage.onShown();
        workspace.revalidate(); workspace.repaint();
        if (panel.getClientProperty("firstInput") instanceof Component input) {
            SwingUtilities.invokeLater(input::requestFocusInWindow);
        }
    }

    private void openRecordAction(StaffRecordsPanel.Action action, String id) {
        if (busy()) return;
        Page destination = switch(action) {
            case REGISTER_ITEM, REGISTER_STUDENT -> Page.REGISTER;
            case RETURN -> Page.RETURN;
            case LOSS -> Page.LOSS;
            case REPAIR -> Page.REPAIR;
            case PAYMENT -> Page.PAYMENT;
            case INVOICE -> Page.INVOICES;
            case STUDENT_HISTORY -> throw new IllegalArgumentException("History is handled by records");
        };
        JPanel existing=pages.get(destination);
        if(existing!=null && JOptionPane.showConfirmDialog(window,
                "Open a fresh "+destination.title+" form? Existing inputs and displayed results in that form will be cleared. Recorded operations are not undone.",
                "Open record action", JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION) return;
        JPanel panel=destination.factory.get();
        String field=switch(action){
            case REGISTER_ITEM, REPAIR -> "Item ID:";
            case REGISTER_STUDENT -> "Student ID:";
            case RETURN, LOSS -> "Loan ID:";
            case PAYMENT, INVOICE -> "Charge ID:";
            default -> throw new IllegalArgumentException("Unsupported action");
        };
        if(!StaffUiTheme.prefill(panel,field,id)) {
            JOptionPane.showMessageDialog(window,"Unable to populate the selected form.");return;
        }
        if(existing!=null) workspace.remove(existing);
        panel.addPropertyChangeListener(StaffUiTheme.BUSY,e -> updateNavigation());
        pages.put(destination,panel); workspace.add(panel,destination.name());
        showPage(destination);
    }

    private void bind(String key,String name,Runnable action){JRootPane root=window.getRootPane();root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);root.getActionMap().put(name,new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){if(!busy())action.run();}});}
    private void globalSearch(){
        if(busy())return;
        String term=JOptionPane.showInputDialog(window,"Search equipment, loans, students, charges and invoices:");if(term==null||term.isBlank())return;
        JButton close=new JButton("Close");JDialog dialog=new JDialog(window,"Global search",true);JLabel info=new JLabel("Searching database…");
        var model=new javax.swing.DefaultListModel<org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType>();
        JList<org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType> list=new JList<>(model);
        JButton open=new JButton("Open matching records");open.setEnabled(false);list.addListSelectionListener(e->open.setEnabled(list.getSelectedValue()!=null));
        open.addActionListener(e->{var selected=list.getSelectedValue();if(selected==null)return;dialog.dispose();JPanel old=pages.remove(Page.RECORDS);if(old!=null)workspace.remove(old);StaffRecordsPanel records=new StaffRecordsPanel(this::openRecordAction);pages.put(Page.RECORDS,records);workspace.add(records,Page.RECORDS.name());current=Page.RECORDS;layout.show(workspace,Page.RECORDS.name());updateNavigation();workspace.revalidate();workspace.repaint();records.openSearch(selected,term);});
        close.addActionListener(e->dialog.dispose());JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT));buttons.add(close);buttons.add(open);JPanel body=new JPanel(new BorderLayout(8,8));body.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));body.add(info,BorderLayout.NORTH);body.add(new JScrollPane(list),BorderLayout.CENTER);body.add(buttons,BorderLayout.SOUTH);dialog.setContentPane(body);dialog.setSize(470,300);dialog.setLocationRelativeTo(window);dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        new SwingWorker<java.util.List<org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType>,Void>(){
            protected java.util.List<org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType> doInBackground()throws Exception{var repo=new org.example.equipmentlending.repository.JdbcStaffRecordsRepository();var matches=new java.util.ArrayList<org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType>();for(var type:org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType.values())if(!repo.find(type,term,"All statuses",0,1).rows().isEmpty())matches.add(type);return matches;}
            protected void done(){if(!dialog.isDisplayable())return;try{var matches=get();for(var type:matches)model.addElement(type);info.setText(matches.isEmpty()?"No matching records.":"Select a matching category to view records.");if(!matches.isEmpty())list.setSelectedIndex(0);}catch(Exception ex){info.setText("Search failed. Check database connection.");}}
        }.execute();dialog.setVisible(true);
    }
    private JPanel overview() {
        JPanel root=new JPanel(new BorderLayout(0,8));
        root.setBorder(BorderFactory.createEmptyBorder(14,20,10,20));
        root.add(StaffUiTheme.heading("OVERVIEW", "Operations dashboard", "Manage equipment circulation and financial operations."),BorderLayout.NORTH);
        JPanel content=new DashboardContent(); content.setOpaque(false);
        JPanel statistics=new JPanel(new BorderLayout(0,8));statistics.setOpaque(false);
        JPanel statsHeader=new JPanel(new BorderLayout());statsHeader.setOpaque(false);
        countStatus=StaffUiTheme.label("Live database overview",12,false,StaffUiTheme.MUTED);
        refreshButton=new JButton("Refresh");refreshButton.addActionListener(e->refreshCounts());
        statsHeader.add(countStatus,BorderLayout.CENTER);JPanel quickActions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));quickActions.setOpaque(false); JButton browse=new JButton("Browse records");browse.addActionListener(e->showPage(Page.RECORDS));quickActions.add(browse);quickActions.add(refreshButton);statsHeader.add(quickActions,BorderLayout.EAST);statistics.add(statsHeader,BorderLayout.NORTH);
        JPanel tiles=new JPanel(new GridLayout(1,4,10,10));tiles.setOpaque(false);countLabels=new JLabel[4];
        String[] names={"Active loans","Available items","Overdue loans","Unpaid charges"};
        for(int i=0;i<4;i++){
            JPanel tile=new JPanel(new BorderLayout(0,6));tile.setBackground(StaffUiTheme.SURFACE);tile.setBorder(StaffUiTheme.cardBorder(10));
            countLabels[i]=StaffUiTheme.label("—",26,true,StaffUiTheme.INK);tile.add(countLabels[i],BorderLayout.CENTER);
            tile.add(StaffUiTheme.label(names[i],12,true,StaffUiTheme.MUTED),BorderLayout.NORTH);tiles.add(tile);
        }
        statistics.add(tiles,BorderLayout.CENTER);content.add(statistics,BorderLayout.NORTH);
        JPanel modules=new JPanel(new GridLayout(3,2,8,8)); modules.setOpaque(false);
        for(Page page:Page.values()) if(page!=Page.HOME && page!=Page.RECORDS && page!=Page.MANAGE) {
            JButton card=StaffUiTheme.navigationCard(page.icon,page.category,page.title,page.description,()->showPage(page));modules.add(card);
        }
        content.add(modules,BorderLayout.CENTER);
        JScrollPane scroll=new JScrollPane(content); StaffUiTheme.cleanScroll(scroll, false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);root.add(scroll,BorderLayout.CENTER);
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter(){public void componentResized(java.awt.event.ComponentEvent e){
            int cols=scroll.getViewport().getWidth()<620?2:4; if(((GridLayout)tiles.getLayout()).getColumns()!=cols){tiles.setLayout(new GridLayout(0,cols,10,10));tiles.revalidate();}
            int moduleCols=scroll.getViewport().getWidth()<560?1:2;if(((GridLayout)modules.getLayout()).getColumns()!=moduleCols){modules.setLayout(new GridLayout(0,moduleCols,8,8));modules.revalidate();}
        }});
        root.add(StaffUiTheme.label("6 workflows  ·  Staff workspace",11,false,StaffUiTheme.MUTED),BorderLayout.SOUTH);
        return root;
    }
    private static final class DashboardContent extends JPanel implements Scrollable {
        DashboardContent() { super(new BorderLayout(0,8)); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction) { return Math.max(16,r.height-16); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return getParent()!=null && getParent().getHeight()>=getPreferredSize().height; }
    }
    private void refreshCounts(){
        if(countLabels==null)return;
        if(countsLoading){refreshQueued=true;return;}
        countsLoading=true;refreshButton.setEnabled(false);countStatus.setText("Refreshing live counts…");
        for(JLabel label:countLabels)label.setText("—");
        new SwingWorker<JdbcStaffReadRepository.Counts,Void>(){
            protected JdbcStaffReadRepository.Counts doInBackground() throws Exception{return new JdbcStaffReadRepository().counts(LocalDate.now());}
            protected void done(){try{
                var counts=get();long[] values={counts.active(),counts.available(),counts.overdue(),counts.unpaid()};
                for(int i=0;i<values.length;i++)countLabels[i].setText(Long.toString(values[i]));
                countStatus.setText("Updated at "+LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            }catch(InterruptedException ex){Thread.currentThread().interrupt();countStatus.setText("Refresh interrupted.");}
            catch(Exception ex){countStatus.setText("Counts unavailable — check database and refresh.");}
            finally{countsLoading=false;refreshButton.setEnabled(true);if(refreshQueued){refreshQueued=false;if(current==Page.HOME && window.isDisplayable())refreshCounts();}}}
        }.execute();
    }
}
