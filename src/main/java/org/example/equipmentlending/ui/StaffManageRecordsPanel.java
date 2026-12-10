package org.example.equipmentlending.ui;

import org.example.equipmentlending.repository.JdbcRecordManagementRepository;
import org.example.equipmentlending.repository.JdbcRecordManagementRepository.Kind;
import org.example.equipmentlending.repository.JdbcRecordManagementRepository.Entry;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** The same master-data workspace is available from setup and the dashboard. */
public final class StaffManageRecordsPanel extends JPanel {
    private final JComboBox<Kind> kind=new JComboBox<>(Kind.values());
    private final JTextField search=new JTextField(15);
    private final JButton refresh=new JButton("Search / refresh"), add=new JButton("Add record"), edit=new JButton("Edit selected"), csv=new JButton("Import CSV"), template=new JButton("CSV template"), prev=new JButton("Previous"), next=new JButton("Next");
    private final JButton viewQr = new JButton("View QR");
    private final JButton batchQr = new JButton("Print QR labels");
    private final JLabel status=new JLabel("Ready");
    private final DefaultTableModel model=new DefaultTableModel(){public boolean isCellEditable(int r,int c){return false;} public Class<?> getColumnClass(int c){return c==0?Integer.class:String.class;}};
    private final JTable table=new JTable(model);
    private List<Entry> rows=List.of(); private int offset; private boolean busy, hasNext, reading, searchDirty, searchPending; private final Timer liveTimer; private static final int PAGE=12;
    public StaffManageRecordsPanel(){super(new BorderLayout(0,10));setBorder(BorderFactory.createEmptyBorder(16,20,12,20));
        JPanel top=new JPanel(new BorderLayout(0,8));top.add(StaffUiTheme.heading("RECORDS","Manage records","Add or edit students, staff, teachers and equipment."),BorderLayout.NORTH);
        JPanel filters=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));filters.add(kind);filters.add(search);filters.add(refresh);top.add(filters,BorderLayout.SOUTH);add(top,BorderLayout.NORTH);
        table.setRowHeight(26);table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);table.setAutoCreateRowSorter(true);
        javax.swing.table.DefaultTableCellRenderer centered =
            new javax.swing.table.DefaultTableCellRenderer();
        centered.setHorizontalAlignment(SwingConstants.CENTER);
        table.setDefaultRenderer(Object.class, centered);
        table.setDefaultRenderer(String.class, centered);
        table.setDefaultRenderer(Integer.class, centered);
        var headerRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focus, row, col) -> {
            Component component = headerRenderer.getTableCellRendererComponent(
                t, value, selected, focus, row, col);
            if (component instanceof JLabel label) {
                label.setHorizontalAlignment(SwingConstants.CENTER);
            }
            return component;
        });JScrollPane scroll=new JScrollPane(table);StaffUiTheme.cleanScroll(scroll,false);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll,BorderLayout.CENTER);
        JPanel bottom=new JPanel(new BorderLayout(0,6));JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));for(JButton b:new JButton[]{add,edit,csv,template,viewQr,batchQr})actions.add(b);bottom.add(actions,BorderLayout.NORTH);JPanel page=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));page.add(prev);page.add(next);JPanel footer=new JPanel(new BorderLayout());footer.add(status,BorderLayout.CENTER);footer.add(page,BorderLayout.EAST);bottom.add(footer,BorderLayout.SOUTH);add(bottom,BorderLayout.SOUTH);
        kind.addActionListener(e->{offset=0;load();});refresh.addActionListener(e->{offset=0;load();});search.addActionListener(e->{offset=0;load();});prev.addActionListener(e->{offset=Math.max(0,offset-PAGE);load();});next.addActionListener(e->{offset+=PAGE;load();});add.addActionListener(e->form(null));edit.addActionListener(e->{int i=table.getSelectedRow();if(i>=0)form(rows.get(table.convertRowIndexToModel(i)));});viewQr.addActionListener(e->showEquipmentQr());batchQr.addActionListener(e->EquipmentBatchQrDialog.show(this));csv.addActionListener(e->importFile());template.addActionListener(e->saveTemplate());table.getSelectionModel().addListSelectionListener(e->controls());
        liveTimer=StaffLiveSearch.debounce(search,()->{searchDirty=true;table.clearSelection();controls();},()->{if(isShowing()){offset=0;load();}});controls();
    }
    void openEquipment(int id){
        if(busy)return;
        search.setText("id:"+id);
        kind.setSelectedItem(Kind.EQUIPMENT);
        offset=0;load();
    }
    public void onShown(){if(!busy){offset=0;load();}}
    private Kind current(){return (Kind)kind.getSelectedItem();}
    private void controls(){boolean ready=!busy&&!reading&&!searchDirty;kind.setEnabled(!busy&&!reading);search.setEnabled(!busy);refresh.setEnabled(!busy&&!reading);add.setEnabled(ready);edit.setEnabled(ready&&table.getSelectedRow()>=0);csv.setEnabled(ready);template.setEnabled(ready);batchQr.setVisible(current()==Kind.EQUIPMENT);batchQr.setEnabled(ready&&current()==Kind.EQUIPMENT);viewQr.setVisible(current()==Kind.EQUIPMENT);viewQr.setEnabled(ready&&current()==Kind.EQUIPMENT&&table.getSelectedRow()>=0);prev.setEnabled(ready&&offset>0);next.setEnabled(ready&&hasNext);}
    private <T> void run(String message,Callable<T> job,Consumer<T> success){if(busy)return;busy=true;putClientProperty(StaffUiTheme.BUSY,true);controls();status.setText(message);new SwingWorker<T,Void>(){protected T doInBackground()throws Exception{return job.call();}protected void done(){busy=false;putClientProperty(StaffUiTheme.BUSY,false);controls();try{success.accept(get());}catch(Exception ex){Throwable cause=ex.getCause()==null?ex:ex.getCause();status.setText("Operation failed");String msg=cause instanceof SQLException s?"Database rejected the operation (SQL state "+s.getSQLState()+"). Check duplicate IDs/email and permissions.":cause.getMessage();JOptionPane.showMessageDialog(StaffManageRecordsPanel.this,msg,"Unable to complete",JOptionPane.ERROR_MESSAGE);}}}.execute();}
    private void load(){
        liveTimer.stop();if(busy||reading){searchPending=true;searchDirty=true;controls();return;}
        searchPending=false;searchDirty=false;reading=true;
        Kind k=current();String term=search.getText().trim();int start=offset;
        rows=List.of();hasNext=false;model.setRowCount(0);model.setColumnIdentifiers(switch(k){case STUDENTS->new String[]{"ID","Full name","Email","Active"};case EQUIPMENT->new String[]{"ID","Name","Type","Location"};default->new String[]{"ID","Full name"};});
        controls();status.setText("Loading records...");
        new SwingWorker<List<Entry>,Void>(){
            protected List<Entry> doInBackground()throws Exception{return new JdbcRecordManagementRepository().list(k,term,start,PAGE+1);}
            protected void done(){try{
                var result=get();if(searchDirty)return;
                hasNext=result.size()>PAGE;rows=result.subList(0,Math.min(result.size(),PAGE));
                for(Entry e:rows)model.addRow(k==Kind.STAFF||k==Kind.TEACHERS?new Object[]{e.id(),e.name()}:new Object[]{e.id(),e.name(),e.detail(),e.extra()});
                if(k==Kind.EQUIPMENT && term.matches("id:[0-9]+") && rows.size()==1)table.setRowSelectionInterval(0,0);
                status.setText("Page "+(start/PAGE+1)+" - "+rows.size()+" records");
            }catch(Exception ex){status.setText("Search failed. Check database connection and retry.");}
            finally{reading=false;controls();if(searchPending)load();}}
        }.execute();
    }
    private void form(Entry existing){Kind k=current();JTextField id=new JTextField(existing==null?"":Integer.toString(existing.id())),name=new JTextField(existing==null?"":existing.name()),detail=new JTextField(existing==null?"":existing.detail()),location=new JTextField(existing==null?"":existing.extra());JComboBox<String> type=new JComboBox<>(new String[]{"LAPTOP","CAMERA","PROJECTOR"});JCheckBox active=new JCheckBox("Active",existing==null||Boolean.parseBoolean(existing.extra()));if(existing!=null){id.setEditable(false);type.setSelectedItem(existing.detail());type.setEnabled(false);}JPanel fields=new JPanel(new GridLayout(0,2,8,8));fields.add(new JLabel("ID"));fields.add(id);fields.add(new JLabel("Name"));fields.add(name);if(k==Kind.STUDENTS){fields.add(new JLabel("University email"));fields.add(detail);fields.add(new JLabel("Enrollment status"));fields.add(active);}if(k==Kind.EQUIPMENT){fields.add(new JLabel("Type"));fields.add(type);fields.add(new JLabel("Storage location"));fields.add(location);}if(JOptionPane.showConfirmDialog(this,fields,existing==null?"Add "+k:"Edit "+k,JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{Entry e=new Entry(Integer.parseInt(id.getText().trim()),name.getText(),k==Kind.EQUIPMENT?(String)type.getSelectedItem():detail.getText(),k==Kind.STUDENTS?Boolean.toString(active.isSelected()):location.getText());run("Saving record…",()->{var repo=new JdbcRecordManagementRepository();if(existing==null)repo.add(k,e);else repo.edit(k,e);return true;},ok->{JOptionPane.showMessageDialog(this,"Record saved.");load();});}catch(NumberFormatException ex){JOptionPane.showMessageDialog(this,"Enter a positive whole-number ID.");}}
    private record QrPreview(
        org.example.equipmentlending.repository.EquipmentQrRepository.EquipmentLabel equipment,
        java.awt.image.BufferedImage image
    ) {}

    private void showEquipmentQr() {

        if (busy || reading || searchDirty ||
            current() != Kind.EQUIPMENT) {
            return;
        }

        int selected = table.getSelectedRow();

        if (selected < 0) {
            return;
        }

        int id = rows.get(
            table.convertRowIndexToModel(selected)
        ).id();

        run("Loading equipment QR...", () -> {

            var equipment =
                new org.example.equipmentlending.repository.EquipmentQrRepository()
                    .findById(id)
                    .orElseThrow(() ->
                        new IllegalStateException(
                            "Equipment no longer exists."
                        )
                    );

            var image =
                org.example.equipmentlending.service.EquipmentQrService
                    .generate(equipment.token(), 288);

            return new QrPreview(equipment, image);

        }, preview -> {

            status.setText("Equipment QR ready");

            EquipmentQrDialog.show(
                this, preview.equipment(), preview.image()
            );
        });
    }

    private void saveTemplate(){Kind k=current();JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new java.io.File(k.name().toLowerCase(java.util.Locale.ROOT)+"-template.csv"));if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;Path path=chooser.getSelectedFile().toPath();if(!path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))path=Path.of(path.toString()+".csv");try{java.nio.file.Files.writeString(path,k.header+System.lineSeparator(),java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE_NEW);JOptionPane.showMessageDialog(this,"CSV template saved. Add one record per row.");}catch(java.io.IOException ex){JOptionPane.showMessageDialog(this,"Could not save template. Choose a new writable filename.");}}
    private void importFile(){Kind k=current();JFileChooser chooser=new JFileChooser();chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("CSV files","csv"));if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;Path path=chooser.getSelectedFile().toPath();if(JOptionPane.showConfirmDialog(this,"Import new "+k+" records?\nRequired header: "+k.header+"\n"+(k==Kind.EQUIPMENT?"Type: LAPTOP, CAMERA or PROJECTOR.\n":k==Kind.STUDENTS?"Active: true or false.\n":"")+"Existing records will not be overwritten; any rejected row rolls back the entire import.","Confirm import",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;run("Importing records…",()->new JdbcRecordManagementRepository().importCsv(k,path),count->{JOptionPane.showMessageDialog(this,count+" records imported.");offset=0;load();});}
}
