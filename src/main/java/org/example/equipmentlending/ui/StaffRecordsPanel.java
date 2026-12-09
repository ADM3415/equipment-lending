package org.example.equipmentlending.ui;

import org.example.equipmentlending.repository.JdbcStaffRecordsRepository;
import org.example.equipmentlending.repository.JdbcStaffRecordsRepository.RecordType;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.concurrent.ExecutionException;

/** Search and inspect database records, without modifying them. */
final class StaffRecordsPanel extends JPanel {
    private final JComboBox<RecordType> type=new JComboBox<>(RecordType.values());
    private final JComboBox<String> status=new JComboBox<>();
    private final JTextField query=new JTextField(12);
    private final JButton search=new JButton("Search"), refresh=new JButton("Refresh"), previous=new JButton("Previous"), next=new JButton("Next"), details=new JButton("Details");
    private final JLabel message=StaffUiTheme.label("Ready",13,false,StaffUiTheme.MUTED);
    private final JLabel pageLabel=StaffUiTheme.label("Page 1",13,true,StaffUiTheme.INK);
    private final DefaultTableModel model=new DefaultTableModel(){@Override public boolean isCellEditable(int r,int c){return false;}};
    private final JTable table=new JTable(model);
    enum Action { REGISTER_ITEM, REGISTER_STUDENT, RETURN, LOSS, REPAIR, PAYMENT, INVOICE, STUDENT_HISTORY }
    private record Choice(String title, Action action, String id) { public String toString(){return title;} }
    private final java.util.function.BiConsumer<Action,String> actionHandler;
    private final JButton operation=new JButton("Actions…"), export=new JButton("Export CSV…");
    private final JScrollPane scroll;
    private int pageSize=8;
    private boolean resizePending;
    private final Timer resizeTimer=new Timer(220,e->adjustPageSize());
    private boolean loading, more, initialized, searchPending, searchDirty;
    private final Timer liveTimer;
    private int page;
    private String appliedQuery="", appliedStatus="All statuses";
    StaffRecordsPanel(java.util.function.BiConsumer<Action,String> actionHandler){
        super(new BorderLayout(0,8));this.actionHandler=actionHandler;setBorder(BorderFactory.createEmptyBorder(14,20,10,20));
        add(StaffUiTheme.heading("RECORDS","Browse records","Search inventory, loan history, students, charges and invoices."),BorderLayout.NORTH);
        JPanel card=new JPanel(new BorderLayout(0,8));card.setBackground(StaffUiTheme.SURFACE);card.setBorder(StaffUiTheme.cardBorder(12));
        JPanel toolbar=new JPanel(new GridBagLayout());toolbar.setOpaque(false);
        GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(3,4,3,4);c.fill=GridBagConstraints.HORIZONTAL;c.gridy=0;c.gridx=0;
        toolbar.add(new JLabel("Record type"),c);c.gridx=1;toolbar.add(new JLabel("Status"),c);c.gridx=2;toolbar.add(new JLabel("Search records"),c);
        c.gridy=1;c.gridx=0;toolbar.add(type,c);c.gridx=1;toolbar.add(status,c);c.gridx=2;c.weightx=1;toolbar.add(query,c);c.gridy=1;c.gridx=3;c.gridwidth=1;c.weightx=0;JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));actions.setOpaque(false);actions.add(search);actions.add(refresh);toolbar.add(actions,c);
        search.setBackground(StaffUiTheme.ACCENT);search.setForeground(Color.WHITE);
        card.add(toolbar,BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        var headerRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focus, row, col) -> {
            Component component = headerRenderer.getTableCellRendererComponent(
                t, value, selected, focus, row, col);
            if (component instanceof JLabel label) {
                label.setHorizontalAlignment(SwingConstants.CENTER);
            }
            return component;
        });table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);table.setRowHeight(30);table.setShowGrid(false);table.setIntercellSpacing(new Dimension(0,0));table.getTableHeader().setPreferredSize(new Dimension(0,30));table.setFillsViewportHeight(true);table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setDefaultRenderer(Object.class,new javax.swing.table.DefaultTableCellRenderer(){
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col){
                super.getTableCellRendererComponent(t,value,selected,focus,row,col);setHorizontalAlignment(SwingConstants.CENTER);setToolTipText(String.valueOf(value));setBorder(BorderFactory.createEmptyBorder(0,8,0,8));
                if(!selected){setBackground(row%2==0?StaffUiTheme.SURFACE:StaffUiTheme.BACKGROUND);setForeground(StaffUiTheme.INK);
                String v=String.valueOf(value);if(java.util.Set.of("GOOD","IN_STOCK","PAID","SENT","ACTIVE").contains(v))setForeground(StaffUiTheme.HIGHLIGHT);
                else if(java.util.Set.of("LOST","PHYSICAL_DAMAGE","SOFTWARE_ISSUE","UNSPECIFIED_DAMAGE","UNPAID","CLOSED_LOST","NOT_SENT").contains(v))setForeground(StaffUiTheme.dark?new Color(0xFFB4A9):new Color(0xA62D24));}
                return this;}
        });table.getTableHeader().setReorderingAllowed(false);table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        scroll=new JScrollPane(table);StaffUiTheme.cleanScroll(scroll,false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        resizeTimer.setRepeats(false);
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter(){public void componentResized(java.awt.event.ComponentEvent e){resizeTimer.restart();}});
        card.add(scroll,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout(6,6));footer.setOpaque(false);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));controls.setOpaque(false);controls.add(export);controls.add(operation);controls.add(details);controls.add(previous);controls.add(pageLabel);controls.add(next);
        footer.add(message,BorderLayout.NORTH);footer.add(controls,BorderLayout.CENTER);card.add(footer,BorderLayout.SOUTH);add(card,BorderLayout.CENTER);
        updateStatuses();type.addActionListener(e->{updateStatuses();if(initialized)searchFirst();});status.addActionListener(e->{if(initialized&&!loading)searchFirst();});
        search.addActionListener(e->searchFirst());query.addActionListener(e->searchFirst());refresh.addActionListener(e->searchFirst());
        previous.addActionListener(e->{if(page>0)load(page-1);});next.addActionListener(e->{if(more)load(page+1);});details.addActionListener(e->showDetails());operation.addActionListener(e->chooseAction());export.addActionListener(e->exportPage());
        table.getSelectionModel().addListSelectionListener(e->updateControls());
        table.addMouseListener(new java.awt.event.MouseAdapter(){@Override public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2&&!loading)showDetails();}});
        liveTimer=StaffLiveSearch.debounce(query,()->{if(initialized){searchDirty=true;table.clearSelection();updateControls();}},()->{if(initialized && isShowing())searchFirst();});
        updateControls();initialized=true;
    }
    private RecordType selectedType(){return (RecordType)type.getSelectedItem();}
    private void updateStatuses(){boolean old=initialized;initialized=false;status.removeAllItems();status.addItem("All statuses");for(String s:selectedType().statuses())status.addItem(s);initialized=old;}
    void onShown(){if(!loading){pageSize=visibleRows();searchFirst();}}
    private int visibleRows(){int height=scroll.getViewport().getHeight();return height<=0?8:Math.max(1,Math.min(JdbcStaffRecordsRepository.PAGE_SIZE,height/table.getRowHeight()));}
    private void adjustPageSize(){if(!isShowing()||searchDirty)return;int size=visibleRows();if(size==pageSize)return;if(loading){resizePending=true;return;}pageSize=size;load(0);}
    private java.util.List<Choice> choices(){
        int row=table.getSelectedRow(); if(row<0||loading||searchDirty)return java.util.List.of();
        row=table.convertRowIndexToModel(row);String id=String.valueOf(model.getValueAt(row,0));
        java.util.List<Choice> list=new java.util.ArrayList<>();
        switch(selectedType()){
            case EQUIPMENT -> {if("IN_STOCK".equals(value(row,5))){if("GOOD".equals(value(row,3)))list.add(new Choice("Register loan",Action.REGISTER_ITEM,id));else if(java.util.Set.of("PHYSICAL_DAMAGE","SOFTWARE_ISSUE","UNSPECIFIED_DAMAGE").contains(value(row,3)))list.add(new Choice("Declare repair",Action.REPAIR,id));}}
            case LOANS -> {if("ACTIVE".equals(value(row,5))){list.add(new Choice("Return equipment",Action.RETURN,id));list.add(new Choice("Report loss",Action.LOSS,id));}}
            case STUDENTS -> {if("ACTIVE".equals(value(row,2)))list.add(new Choice("Register loan",Action.REGISTER_STUDENT,id));list.add(new Choice("View loan history",Action.STUDENT_HISTORY,id));}
            case CHARGES -> {if("UNPAID".equals(value(row,5)))list.add(new Choice("Record payment",Action.PAYMENT,id));list.add(new Choice("Create or view invoice",Action.INVOICE,id));}
            case INVOICES -> list.add(new Choice("Open invoice (review / send)",Action.INVOICE,value(row,1)));
        }
        return list;
    }
    private String value(int row,int col){return String.valueOf(model.getValueAt(row,col));}
    private void chooseAction(){var options=choices();if(options.isEmpty())return;Choice selected=options.size()==1?options.get(0):(Choice)JOptionPane.showInputDialog(this,"Choose an action. Nothing will be submitted automatically.","Record actions",JOptionPane.PLAIN_MESSAGE,null,options.toArray(),options.get(0));if(selected==null)return;
        if(selected.action()==Action.STUDENT_HISTORY){boolean old=initialized;initialized=false;type.setSelectedItem(RecordType.LOANS);query.setText("student:"+selected.id());initialized=old;searchFirst();}else actionHandler.accept(selected.action(),selected.id());
    }
    private void searchFirst(){liveTimer.stop();searchDirty=true;updateControls();if(loading){searchPending=true;return;}searchPending=false;searchDirty=false;appliedQuery=query.getText();appliedStatus=(String)status.getSelectedItem();load(0);}
    private void updateControls(){type.setEnabled(!loading);status.setEnabled(!loading);query.setEnabled(true);search.setEnabled(!loading);refresh.setEnabled(!loading);previous.setEnabled(!loading&&!searchDirty&&page>0);next.setEnabled(!loading&&!searchDirty&&more);details.setEnabled(!loading&&!searchDirty&&table.getSelectedRow()>=0);operation.setEnabled(!choices().isEmpty());export.setEnabled(!loading&&!searchDirty&&model.getRowCount()>0);}
    private void load(int requested){
        if(loading)return;RecordType selected=selectedType();String term=appliedQuery,filter=appliedStatus;loading=true;more=false;page=requested;int limit=pageSize;
        model.setDataVector(new Object[0][],selected.columns());message.setText("Loading records…");pageLabel.setText("Page "+(page+1));updateControls();
        new SwingWorker<JdbcStaffRecordsRepository.Page,Void>(){
            @Override protected JdbcStaffRecordsRepository.Page doInBackground()throws Exception{return new JdbcStaffRecordsRepository().find(selected,term,filter,requested,limit);}
            @Override protected void done(){try{
                var result=get();if(searchDirty)return;model.setDataVector(result.rows().toArray(String[][]::new),selected.columns());more=result.hasNext();
                if(selected==RecordType.EQUIPMENT && term.matches("id:[0-9]+") && model.getRowCount()==1)table.setRowSelectionInterval(0,0);
                for(int i=0;i<table.getColumnCount();i++)table.getColumnModel().getColumn(i).setPreferredWidth(i==0?100:155);
                message.setText(result.rows().isEmpty()?"No matching records.":result.rows().size()+(result.rows().size()==1?" record":" records")+" on this page"+(more?" · more available":""));
            }catch(InterruptedException ex){Thread.currentThread().interrupt();message.setText("Loading interrupted.");}
            catch(ExecutionException ex){message.setText("Unable to load records. Check database connection and retry.");}
            finally{loading=false;updateControls();if(searchPending){searchFirst();}else if(resizePending&&!searchDirty){resizePending=false;adjustPageSize();}}}
        }.execute();
    }
    void focusSearch(){query.requestFocusInWindow();}
    void openSearch(RecordType recordType,String term){initialized=false;type.setSelectedItem(recordType);updateStatuses();query.setText(term);initialized=true;searchFirst();}
    private static String csv(Object value){String text=String.valueOf(value);if(text.stripLeading().matches("(?s)^[=+@-].*")||text.startsWith("\t")||text.startsWith("\r"))text="'"+text;return "\""+text.replace("\"","\"\"")+"\"";}
    private void exportPage(){
        if(loading||searchDirty||model.getRowCount()==0)return;
        JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new java.io.File("records.csv"));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        java.io.File file=chooser.getSelectedFile();if(!file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))file=new java.io.File(file.getPath()+".csv");
        if(file.exists()&&JOptionPane.showConfirmDialog(this,"Replace existing file?","Export",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        StringBuilder out=new StringBuilder("\uFEFF");for(int c=0;c<model.getColumnCount();c++){if(c>0)out.append(',');out.append(csv(model.getColumnName(c)));}out.append("\r\n");
        for(int r=0;r<table.getRowCount();r++){int m=table.convertRowIndexToModel(r);for(int c=0;c<model.getColumnCount();c++){if(c>0)out.append(',');out.append(csv(model.getValueAt(m,c)));}out.append("\r\n");}
        try{java.nio.file.Files.writeString(file.toPath(),out,java.nio.charset.StandardCharsets.UTF_8);message.setText("Exported current page.");}catch(java.io.IOException ex){JOptionPane.showMessageDialog(this,"Could not save the CSV file.","Export",JOptionPane.ERROR_MESSAGE);}
    }
    private void showDetails(){int row=table.getSelectedRow();if(row<0||loading||searchDirty)return;row=table.convertRowIndexToModel(row);StringBuilder text=new StringBuilder();for(int col=0;col<model.getColumnCount();col++)text.append(model.getColumnName(col)).append(": ").append(model.getValueAt(row,col)).append("\n\n");
        JTextArea body=new JTextArea(text.toString(),14,40);body.setEditable(false);body.setLineWrap(true);body.setWrapStyleWord(true);body.setCaretPosition(0);JScrollPane scroll=new JScrollPane(body);StaffUiTheme.cleanScroll(scroll,false);JOptionPane.showMessageDialog(this,scroll,"Record details",JOptionPane.PLAIN_MESSAGE);
    }
}
