package org.example.equipmentlending.ui;

import org.example.equipmentlending.repository.EquipmentQrRepository;
import org.example.equipmentlending.repository.EquipmentQrRepository.EquipmentLabel;
import org.example.equipmentlending.service.EquipmentQrService;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.print.*;
import java.util.ArrayList;
import java.util.List;

final class EquipmentBatchQrDialog {
    private static final int PER_PAGE = 12;
    private static final int LIMIT = 240;
    private static final double W = 595.28, H = 841.89, M = 30;
    private record Label(EquipmentLabel item, BufferedImage qr) {}

    static void show(Component parent) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent),
            "Print equipment QR labels", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(8,8));
        root.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JLabel status = new JLabel("Loading equipment...");
        root.add(status, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout());
        root.add(center, BorderLayout.CENTER);
        JButton close = new JButton("Close");
        close.addActionListener(e -> dialog.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(close); root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root); dialog.setSize(780,540); dialog.setLocationRelativeTo(parent);
        new SwingWorker<List<EquipmentLabel>,Void>() {
            protected List<EquipmentLabel> doInBackground() throws Exception {
                return new EquipmentQrRepository().listLabels();
            }
            protected void done() {
                if (!dialog.isDisplayable()) return;
                try {
                    List<EquipmentLabel> items = get();
                    boolean[] selected = new boolean[items.size()];
                    AbstractTableModel model = new AbstractTableModel() {
                        public int getRowCount(){ return items.size(); }
                        public int getColumnCount(){ return 5; }
                        public String getColumnName(int c){ return new String[]{"Print","ID","Name","Type","Location"}[c]; }
                        public Class<?> getColumnClass(int c){ return c==0?Boolean.class:String.class; }
                        public boolean isCellEditable(int r,int c){return c==0;}
                        public Object getValueAt(int r,int c){ var i=items.get(r); return switch(c){case 0 -> selected[r]; case 1 -> i.displayId(); case 2 -> i.name(); case 3 -> i.type(); default -> i.location();}; }
                        public void setValueAt(Object v,int r,int c){ if(c==0){selected[r]=Boolean.TRUE.equals(v);fireTableCellUpdated(r,c);} }
                    };
                    JTable table = new JTable(model); table.setAutoCreateRowSorter(true);
                    table.setRowHeight(26); table.getColumnModel().getColumn(0).setMaxWidth(65);
                    center.add(new JScrollPane(table), BorderLayout.CENTER);
                    JButton all=new JButton("Select all"), none=new JButton("Clear"), preview=new JButton("Preview labels");
                    actions.add(all,0); actions.add(none,1); actions.add(preview,2);
                    Runnable update=()->{int n=0;for(boolean b:selected)if(b)n++;status.setText(n+" selected / "+items.size()+" equipment records (max "+LIMIT+")");preview.setEnabled(n>0&&n<=LIMIT);};
                    model.addTableModelListener(e->update.run());
                    all.addActionListener(e->{java.util.Arrays.fill(selected,true);model.fireTableDataChanged();});
                    none.addActionListener(e->{java.util.Arrays.fill(selected,false);model.fireTableDataChanged();});
                    preview.addActionListener(e->{
                        if(table.isEditing())table.getCellEditor().stopCellEditing();
                        List<EquipmentLabel> chosen=new ArrayList<>();
                        for(int i=0;i<items.size();i++)if(selected[i])chosen.add(items.get(i));
                        if(chosen.isEmpty()||chosen.size()>LIMIT)return;
                        preview.setEnabled(false);all.setEnabled(false);none.setEnabled(false);table.setEnabled(false);
                        new SwingWorker<List<Label>,Void>(){
                            protected List<Label> doInBackground() throws Exception {
                                List<Label> labels=new ArrayList<>();
                                for(var item:chosen){
                                    var current=new EquipmentQrRepository().findById(item.id()).orElseThrow(()->new IllegalStateException("Equipment no longer exists: "+item.displayId()));
                                    if(!item.token().equals(current.token()))throw new IllegalStateException("Equipment identity changed. Reopen the selection.");
                                    labels.add(new Label(current,EquipmentQrService.generate(current.token(), 384)));
                                }
                                return labels;
                            }
                            protected void done(){if(!dialog.isDisplayable())return;try{showPreview(dialog,get());}catch(Exception ex){JOptionPane.showMessageDialog(dialog,"Unable to prepare labels: "+ex.getMessage(),"QR labels",JOptionPane.ERROR_MESSAGE);}finally{all.setEnabled(true);none.setEnabled(true);table.setEnabled(true);update.run();}}
                        }.execute();
                    });
                    update.run();center.revalidate();actions.revalidate();root.repaint();
                } catch(Exception ex){status.setText("Unable to load equipment records.");}
            }
        }.execute();
        dialog.setVisible(true);
    }

    private static void showPreview(JDialog owner,List<Label> labels){
        JDialog dialog=new JDialog(owner,"A4 QR label preview",Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        int pages=(labels.size()+PER_PAGE-1)/PER_PAGE;
        int[] index={0};
        JPanel canvas=new JPanel(){protected void paintComponent(Graphics graphics){super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();try{double scale=Math.min((getWidth()-16)/W,(getHeight()-16)/H);if(scale<=0)return;g.translate((getWidth()-W*scale)/2,(getHeight()-H*scale)/2);g.scale(scale,scale);g.setColor(Color.WHITE);g.fillRect(0,0,(int)Math.ceil(W),(int)Math.ceil(H));drawSheet(g,labels,index[0]);}finally{g.dispose();}}};
        canvas.setBackground(Color.LIGHT_GRAY);canvas.setPreferredSize(new Dimension(440,620));
        JLabel page=new JLabel();JButton prev=new JButton("Previous"),next=new JButton("Next"),print=new JButton("Print A4 sheets"),close=new JButton("Close");
        Runnable refresh=()->{page.setText("Page "+(index[0]+1)+" / "+pages);prev.setEnabled(index[0]>0);next.setEnabled(index[0]+1<pages);canvas.repaint();};
        prev.addActionListener(e->{index[0]--;refresh.run();});next.addActionListener(e->{index[0]++;refresh.run();});close.addActionListener(e->dialog.dispose());print.addActionListener(e->print(dialog,labels,print));
        JPanel actions=new JPanel();actions.add(prev);actions.add(page);actions.add(next);actions.add(print);actions.add(close);
        dialog.add(canvas);dialog.add(actions,BorderLayout.SOUTH);refresh.run();dialog.pack();dialog.setLocationRelativeTo(owner);dialog.setVisible(true);
    }
    private static void drawSheet(Graphics2D g,List<Label> labels,int page){
        double cw=(W-2*M)/3,ch=(H-2*M)/4;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for(int i=0;i<PER_PAGE&&page*PER_PAGE+i<labels.size();i++){
            Label l=labels.get(page*PER_PAGE+i);Graphics2D cell=(Graphics2D)g.create();
            try{cell.translate(M+(i%3)*cw,M+(i/3)*ch);cell.clipRect(0,0,(int)cw,(int)ch);cell.setColor(Color.BLACK);cell.drawRect(1,1,(int)cw-2,(int)ch-2);cell.setFont(new Font(Font.SANS_SERIF,Font.BOLD,9));center(cell,"EQUIPMENT LENDING",cw,16);cell.drawImage(l.qr(),(int)((cw-120)/2),23,120,120,null);cell.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));center(cell,l.item().displayId(),cw,159);cell.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,10));center(cell,l.item().name(),cw,175);center(cell,l.item().type(),cw,187);}finally{cell.dispose();}
        }
    }
    private static void center(Graphics2D g,String text,double width,int y){
        if(text==null)text="";text=text.replaceAll("[\\p{Cntrl}]"," ");String fitted=text;
        while(!fitted.isEmpty()&&g.getFontMetrics().stringWidth(fitted+(fitted.equals(text)?"":"..."))>width-10)fitted=fitted.substring(0,fitted.length()-1);
        if(!fitted.equals(text))fitted+="...";g.drawString(fitted,(int)((width-g.getFontMetrics().stringWidth(fitted))/2),y);
    }
    private static void print(JDialog parent,List<Label> labels,JButton button){
        PrinterJob job=PrinterJob.getPrinterJob();job.setJobName("Equipment QR labels");
        Paper paper=new Paper();paper.setSize(W,H);paper.setImageableArea(M,M,W-2*M,H-2*M);PageFormat format=new PageFormat();format.setPaper(paper);format.setOrientation(PageFormat.PORTRAIT);
        job.setPrintable((graphics,p,index)->{if(index<0||index>=(labels.size()+PER_PAGE-1)/PER_PAGE)return Printable.NO_SUCH_PAGE;Graphics2D g=(Graphics2D)graphics.create();try{double scale=Math.min(p.getImageableWidth()/(W-2*M),p.getImageableHeight()/(H-2*M));g.translate(p.getImageableX(),p.getImageableY());g.scale(scale,scale);g.translate(-M,-M);drawSheet(g,labels,index);return Printable.PAGE_EXISTS;}finally{g.dispose();}},format);
        try{if(!job.printDialog())return;}catch(Exception ex){JOptionPane.showMessageDialog(parent,"No printer available.");return;}
        button.setEnabled(false);new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{job.print();return null;}protected void done(){button.setEnabled(true);if(!parent.isDisplayable())return;try{get();JOptionPane.showMessageDialog(parent,"Label sheets submitted to printer.");}catch(Exception ex){JOptionPane.showMessageDialog(parent,"Printing failed: "+ex.getMessage());}}}.execute();
    }
}
