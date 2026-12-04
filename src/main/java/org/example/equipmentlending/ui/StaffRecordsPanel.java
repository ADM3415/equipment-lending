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
    private final JButton search=new JButton("Search"), refresh=new JButton("Refresh"), previous=new JButton("Previous"), next=new JButton("Next"), details=new JButton("View details");
    private final JLabel message=StaffUiTheme.label("Ready",13,false,StaffUiTheme.MUTED);
    private final JLabel pageLabel=StaffUiTheme.label("Page 1",13,true,StaffUiTheme.INK);
    private final DefaultTableModel model=new DefaultTableModel(){@Override public boolean isCellEditable(int r,int c){return false;}};
    private final JTable table=new JTable(model);
    private boolean loading, more, initialized;
    private int page;
    private String appliedQuery="", appliedStatus="All statuses";
    StaffRecordsPanel(){
        super(new BorderLayout(0,16));setBorder(BorderFactory.createEmptyBorder(24,26,22,26));
        add(StaffUiTheme.heading("RECORDS","Browse records","Search inventory, loan history, students, charges and invoices."),BorderLayout.NORTH);
        JPanel card=new JPanel(new BorderLayout(0,12));card.setBackground(StaffUiTheme.SURFACE);card.setBorder(StaffUiTheme.cardBorder(14));
        JPanel toolbar=new JPanel(new GridBagLayout());toolbar.setOpaque(false);
        GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(3,4,3,4);c.fill=GridBagConstraints.HORIZONTAL;c.gridy=0;c.gridx=0;
        toolbar.add(new JLabel("Record type"),c);c.gridx=1;toolbar.add(new JLabel("Status"),c);c.gridx=2;toolbar.add(new JLabel("Search records"),c);
        c.gridy=1;c.gridx=0;toolbar.add(type,c);c.gridx=1;toolbar.add(status,c);c.gridx=2;c.weightx=1;toolbar.add(query,c);c.gridy=2;c.gridx=0;c.gridwidth=3;c.weightx=1;JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));actions.setOpaque(false);actions.add(search);actions.add(refresh);toolbar.add(actions,c);
        search.setBackground(StaffUiTheme.ACCENT);search.setForeground(Color.WHITE);
        card.add(toolbar,BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);table.setRowHeight(32);table.setFillsViewportHeight(true);table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.getTableHeader().setReorderingAllowed(false);table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        JScrollPane scroll=new JScrollPane(table);StaffUiTheme.cleanScroll(scroll,false);card.add(scroll,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout(6,6));footer.setOpaque(false);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));controls.setOpaque(false);controls.add(details);controls.add(previous);controls.add(pageLabel);controls.add(next);
        footer.add(message,BorderLayout.CENTER);footer.add(controls,BorderLayout.EAST);card.add(footer,BorderLayout.SOUTH);add(card,BorderLayout.CENTER);
        updateStatuses();type.addActionListener(e->{updateStatuses();searchFirst();});status.addActionListener(e->{if(initialized&&!loading)searchFirst();});
        search.addActionListener(e->searchFirst());query.addActionListener(e->searchFirst());refresh.addActionListener(e->searchFirst());
        previous.addActionListener(e->{if(page>0)load(page-1);});next.addActionListener(e->{if(more)load(page+1);});details.addActionListener(e->showDetails());
        table.getSelectionModel().addListSelectionListener(e->updateControls());
        table.addMouseListener(new java.awt.event.MouseAdapter(){@Override public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2&&!loading)showDetails();}});
        updateControls();initialized=true;
    }
    private RecordType selectedType(){return (RecordType)type.getSelectedItem();}
    private void updateStatuses(){boolean old=initialized;initialized=false;status.removeAllItems();status.addItem("All statuses");for(String s:selectedType().statuses())status.addItem(s);initialized=old;}
    void onShown(){if(!loading)searchFirst();}
    private void searchFirst(){if(loading)return;appliedQuery=query.getText();appliedStatus=(String)status.getSelectedItem();load(0);}
    private void updateControls(){type.setEnabled(!loading);status.setEnabled(!loading);query.setEnabled(!loading);search.setEnabled(!loading);refresh.setEnabled(!loading);previous.setEnabled(!loading&&page>0);next.setEnabled(!loading&&more);details.setEnabled(!loading&&table.getSelectedRow()>=0);}
    private void load(int requested){
        if(loading)return;RecordType selected=selectedType();String term=appliedQuery,filter=appliedStatus;loading=true;more=false;page=requested;
        model.setDataVector(new Object[0][],selected.columns());message.setText("Loading records…");pageLabel.setText("Page "+(page+1));updateControls();
        new SwingWorker<JdbcStaffRecordsRepository.Page,Void>(){
            @Override protected JdbcStaffRecordsRepository.Page doInBackground()throws Exception{return new JdbcStaffRecordsRepository().find(selected,term,filter,requested);}
            @Override protected void done(){try{
                var result=get();model.setDataVector(result.rows().toArray(String[][]::new),selected.columns());more=result.hasNext();
                for(int i=0;i<table.getColumnCount();i++)table.getColumnModel().getColumn(i).setPreferredWidth(i==0?100:155);
                message.setText(result.rows().isEmpty()?"No matching records.":result.rows().size()+" records on this page"+(more?" · more available":""));
            }catch(InterruptedException ex){Thread.currentThread().interrupt();message.setText("Loading interrupted.");}
            catch(ExecutionException ex){message.setText("Unable to load records. Check database connection and retry.");}
            finally{loading=false;updateControls();}}
        }.execute();
    }
    private void showDetails(){int row=table.getSelectedRow();if(row<0||loading)return;StringBuilder text=new StringBuilder();for(int col=0;col<model.getColumnCount();col++)text.append(model.getColumnName(col)).append(": ").append(model.getValueAt(row,col)).append("\n\n");
        JTextArea body=new JTextArea(text.toString(),14,40);body.setEditable(false);body.setLineWrap(true);body.setWrapStyleWord(true);body.setCaretPosition(0);JScrollPane scroll=new JScrollPane(body);StaffUiTheme.cleanScroll(scroll,false);JOptionPane.showMessageDialog(this,scroll,"Record details",JOptionPane.PLAIN_MESSAGE);
    }
}
