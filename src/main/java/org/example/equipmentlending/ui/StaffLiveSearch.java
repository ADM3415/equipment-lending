package org.example.equipmentlending.ui;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.event.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Function;

/** Debounced search controls; all Swing state is accessed on the EDT. */
final class StaffLiveSearch {
    private StaffLiveSearch() {}
    static Timer debounce(JTextField field, Runnable changed, Runnable search) {
        Timer timer = new Timer(300, e -> search.run());
        timer.setRepeats(false);
        field.getDocument().addDocumentListener(new DocumentListener() {
            private void update() { changed.run(); timer.restart(); }
            public void insertUpdate(DocumentEvent e) { update(); }
            public void removeUpdate(DocumentEvent e) { update(); }
            public void changedUpdate(DocumentEvent e) { update(); }
        });
        return timer;
    }
    static <T> void dialog(JDialog dialog, String initial, String hint,
                           String actionLabel, Function<String, Callable<List<T>>> query,
                           java.util.function.BiConsumer<T,String> accept) {
        JTextField term = new JTextField(initial, 25);
        JButton find = new JButton("Search"), use = new JButton(actionLabel), cancel = new JButton("Cancel");
        JLabel info = new JLabel(hint);
        DefaultListModel<T> model = new DefaultListModel<>();
        JList<T> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel root = new JPanel(new java.awt.BorderLayout(8,8));
        root.setBorder(BorderFactory.createEmptyBorder(14,14,14,14));
        JPanel top = new JPanel(new java.awt.BorderLayout(8,0));
        top.add(term); top.add(find,java.awt.BorderLayout.EAST); root.add(top,java.awt.BorderLayout.NORTH);
        root.add(new JScrollPane(list),java.awt.BorderLayout.CENTER);
        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
        actions.add(cancel); actions.add(use);
        JPanel bottom = new JPanel(new java.awt.BorderLayout()); bottom.add(info,java.awt.BorderLayout.NORTH);
        bottom.add(actions,java.awt.BorderLayout.SOUTH); root.add(bottom,java.awt.BorderLayout.SOUTH);
        final class State {
            long generation; boolean running, queued, valid;
            String applied = "";
            void invalidate() { generation++; valid=false; use.setEnabled(false); model.clear(); info.setText("Searching..."); }
            void start() {
                if (!dialog.isDisplayable()) return;
                if (running) { queued=true; return; }
                queued=false; running=true; invalidate();
                long ticket=generation; String text=term.getText();
                new SwingWorker<List<T>,Void>() {
                    protected List<T> doInBackground() throws Exception { return query.apply(text).call(); }
                    protected void done() {
                        running=false;
                        if (!dialog.isDisplayable()) return;
                        if (ticket==generation) {
                            try {
                                List<T> rows=get(); rows.forEach(model::addElement);
                                applied=text; valid=true;
                                info.setText(rows.isEmpty()?"No matching records.":rows.size()+" result(s)"+(rows.size()==100?" - refine search for more.":""));
                                if (!rows.isEmpty()) list.setSelectedIndex(0);
                            } catch (Exception ex) { info.setText("Search failed. Check database connection and retry."); }
                        }
                        use.setEnabled(valid && !list.isSelectionEmpty());
                        if (queued) start();
                    }
                }.execute();
            }
        }
        State state = new State();
        Timer timer = debounce(term,state::invalidate,state::start);
        Runnable submit = () -> { timer.stop(); state.start(); };
        find.addActionListener(e -> submit.run());
        use.setEnabled(false);
        list.addListSelectionListener(e -> use.setEnabled(state.valid && !list.isSelectionEmpty()));
        use.addActionListener(e -> { if(state.valid && list.getSelectedValue()!=null) {
            T selected=list.getSelectedValue(); String text=state.applied; dialog.dispose(); accept.accept(selected,text);
        }});
        term.addActionListener(e -> { if(use.isEnabled()) use.doClick(); else submit.run(); });
        cancel.addActionListener(e -> dialog.dispose());
        list.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){int i=list.locationToIndex(e.getPoint());if(e.getClickCount()==2 && i>=0 && list.getCellBounds(i,i).contains(e.getPoint()) && use.isEnabled())use.doClick();}});
        bind(term,"DOWN","searchDown",()->{if(!model.isEmpty()){int i=Math.min(model.size()-1,list.getSelectedIndex()+1);list.setSelectedIndex(Math.max(0,i));list.ensureIndexIsVisible(i);}});
        bind(term,"UP","searchUp",()->{if(!model.isEmpty()){int i=Math.max(0,list.getSelectedIndex()-1);list.setSelectedIndex(i);list.ensureIndexIsVisible(i);}});
        bind(list,"ENTER","searchAccept",()->{if(use.isEnabled())use.doClick();});
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"),"cancelSearch");
        dialog.getRootPane().getActionMap().put("cancelSearch",new AbstractAction(){public void actionPerformed(ActionEvent e){dialog.dispose();}});
        dialog.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){timer.stop();}});
        dialog.setContentPane(root); dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        SwingUtilities.invokeLater(()->{term.requestFocusInWindow();state.start();});
    }
    private static void bind(JComponent c,String key,String name,Runnable action){
        c.getInputMap().put(KeyStroke.getKeyStroke(key),name);
        c.getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});
    }
}
