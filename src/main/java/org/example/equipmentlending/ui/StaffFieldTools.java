package org.example.equipmentlending.ui;

import org.example.equipmentlending.repository.JdbcStaffReadRepository;
import org.example.equipmentlending.repository.JdbcStaffReadRepository.Kind;
import org.example.equipmentlending.repository.JdbcStaffReadRepository.Choice;
import javax.swing.*;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Supplier;

/** Optional pickers write to the same text fields used by the existing validators. */
final class StaffFieldTools {
    private StaffFieldTools() {}
    static JPanel wrap(JTextField field, String text, Runnable action) {
        JPanel row=new JPanel(new BorderLayout(6,0)); row.setOpaque(false);
        JButton button=new JButton(text); button.setMargin(new Insets(5,10,5,10));
        button.addActionListener(e -> action.run()); button.setEnabled(field.isEnabled());
        field.addPropertyChangeListener("enabled",e -> button.setEnabled(field.isEnabled()));
        row.add(field,BorderLayout.CENTER); row.add(button,BorderLayout.EAST); return row;
    }
    static JPanel searchable(JTextField field, Supplier<Kind> kind) {
        field.addMouseListener(new java.awt.event.MouseAdapter(){
            public void mousePressed(java.awt.event.MouseEvent e){
                if(field.isEnabled() && field.isEditable() && java.util.Objects.equals(field.getClientProperty("selectedLookupId"),field.getText())){
                    field.putClientProperty("selectedLookupId",null);field.setText("");
                }
            }
        });
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            private void changed(){field.putClientProperty("selectedLookupId",null);}
            public void insertUpdate(javax.swing.event.DocumentEvent e){changed();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){changed();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){changed();}
        });
        return wrap(field,"Search",()->search(field,kind.get()));
    }
    static JPanel date(JTextField field) { return wrap(field,"Calendar",()->calendar(field)); }
    private static void search(JTextField field, Kind kind) {
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(field),"Select "+kind.name().toLowerCase().replace('_',' '),Dialog.ModalityType.APPLICATION_MODAL);
        // A new lookup starts blank; cancelling preserves the existing form ID.
        StaffLiveSearch.<Choice>dialog(dialog,"","Search by ID or name/details.","Use selection",
            text -> () -> new JdbcStaffReadRepository().search(kind,text),
            (choice,text) -> {field.setText(Integer.toString(choice.id()));field.putClientProperty("selectedLookupId",field.getText());});
        dialog.setSize(640,420);dialog.setLocationRelativeTo(field);dialog.setVisible(true);
    }
    private static void calendar(JTextField field) {
        LocalDate initial; try{initial=LocalDate.parse(field.getText().trim());}catch(Exception ex){initial=LocalDate.now();}
        LocalDate selected = initial;
        YearMonth[] month={YearMonth.from(initial)};
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(field),"Choose date",Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root=new JPanel(new BorderLayout(8,8));root.setBorder(BorderFactory.createEmptyBorder(14,14,14,14));
        JLabel title=new JLabel("",SwingConstants.CENTER); JButton prev=new JButton("‹"),next=new JButton("›"); JPanel header=new JPanel(new BorderLayout());header.add(prev,BorderLayout.WEST);header.add(title);header.add(next,BorderLayout.EAST);root.add(header,BorderLayout.NORTH);
        JPanel days=new JPanel(new GridLayout(7,7,4,4));root.add(days,BorderLayout.CENTER);
        Runnable render=()->{days.removeAll();title.setText(month[0].format(DateTimeFormatter.ofPattern("MMMM uuuu"))); for(String d:new String[]{"Mon","Tue","Wed","Thu","Fri","Sat","Sun"})days.add(new JLabel(d,SwingConstants.CENTER));int offset=month[0].atDay(1).getDayOfWeek().getValue()-1;for(int i=0;i<42;i++){int d=i-offset+1;if(d<1||d>month[0].lengthOfMonth()){days.add(new JLabel());continue;}LocalDate value=month[0].atDay(d);JButton day=new JButton(""+d);day.setMargin(new Insets(2,2,2,2));day.setToolTipText(value.toString());if(value.equals(selected)){day.setBackground(StaffUiTheme.ACCENT);day.setForeground(Color.WHITE);}day.addActionListener(e->{field.setText(value.toString());dialog.dispose();});days.add(day);}days.revalidate();days.repaint();};
        prev.addActionListener(e->{month[0]=month[0].minusMonths(1);render.run();});next.addActionListener(e->{month[0]=month[0].plusMonths(1);render.run();});
        JButton today=new JButton("Today");today.addActionListener(e->{field.setText(LocalDate.now().toString());dialog.dispose();});root.add(today,BorderLayout.SOUTH);render.run();
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);dialog.setContentPane(root);dialog.setSize(400,360);dialog.setLocationRelativeTo(field);dialog.setVisible(true);
    }
}
