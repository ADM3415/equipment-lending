package org.example.equipmentlending.ui;

import org.example.equipmentlending.setup.SetupConfig;
import org.example.equipmentlending.setup.EmailConnectionCheck;
import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import jakarta.mail.AuthenticationFailedException;

/** Integrated workspace email settings. */
final class StaffEmailSettings {
    private StaffEmailSettings() {}
    static boolean isConfigurationFailure(Throwable failure) {
        for(Throwable t=failure;t!=null;t=t.getCause()) {
            if(t instanceof AuthenticationFailedException) return true;
            if(t instanceof IllegalStateException && ("SMTP_USERNAME is not configured.".equals(t.getMessage()) || "SMTP_PASSWORD is not configured.".equals(t.getMessage()))) return true;
        }
        return false;
    }
    static void open(Component parent) {
        JRootPane root = SwingUtilities.getRootPane(parent);
        if (root != null && root.getClientProperty("openEmailSettings") instanceof Runnable action) action.run();
    }

    static JPanel createPanel() {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBorder(BorderFactory.createEmptyBorder(14,20,10,20));
        root.add(StaffUiTheme.heading("CONFIGURATION", "Application settings", "Manage your invoice email configuration."), BorderLayout.NORTH);
        JPanel card = new JPanel(new BorderLayout(0,12));
        card.setBackground(StaffUiTheme.SURFACE);
        card.setBorder(StaffUiTheme.cardBorder(12));
        card.add(StaffUiTheme.label("Invoice email",16,true,StaffUiTheme.INK), BorderLayout.NORTH);
        root.add(card, BorderLayout.CENTER);
        if (SetupConfig.emailOverridden()) {
            card.add(new JLabel("Email settings are overridden by environment variables. Restart without them to edit settings."), BorderLayout.CENTER);
            return root;
        }
        final String savedAddress;
        try { savedAddress = SetupConfig.savedValue("SMTP_USERNAME"); }
        catch (Exception ex) {
            card.add(new JLabel("Saved settings could not be read. Use setup to recover them."), BorderLayout.CENTER);
            return root;
        }
        JTextField address = new JTextField(savedAddress == null ? "" : savedAddress, 32);
        JPasswordField password = new JPasswordField(32);
        JLabel status = StaffUiTheme.label("Ready",13,false,StaffUiTheme.MUTED);
        JButton test = new JButton("Test connection"), save = new JButton("Test and save"), reset = new JButton("Reset changes");
        JPanel form = new JPanel(new GridBagLayout()); form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints(); c.gridx=0; c.gridy=0; c.weightx=1; c.fill=GridBagConstraints.HORIZONTAL; c.anchor=GridBagConstraints.WEST; c.insets=new Insets(4,0,4,0);
        form.add(StaffUiTheme.label("Billing email address",13,true,StaffUiTheme.INK),c); c.gridy++; form.add(address,c);
        c.gridy++; form.add(StaffUiTheme.label("Google app password",13,true,StaffUiTheme.INK),c); c.gridy++; form.add(password,c);
        c.gridy++; form.add(StaffUiTheme.label("Leave password blank to keep the saved password.",12,false,StaffUiTheme.MUTED),c);
        c.gridy++; form.add(StaffUiTheme.label("Connection tests authenticate only; no invoice is sent.",12,false,StaffUiTheme.MUTED),c);
        c.gridy++; form.add(StaffUiTheme.label("Saved passwords are protected by Windows DPAPI.",12,false,StaffUiTheme.MUTED),c);
        JPanel formTop = new JPanel(new BorderLayout()); formTop.setOpaque(false); formTop.add(form,BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(formTop); StaffUiTheme.cleanScroll(scroll,false); card.add(scroll,BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout()); footer.setOpaque(false);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); buttons.setOpaque(false); buttons.add(reset); buttons.add(test); buttons.add(save);
        footer.add(status,BorderLayout.CENTER); footer.add(buttons,BorderLayout.EAST); root.add(footer,BorderLayout.SOUTH);
        save.setBackground(StaffUiTheme.ACCENT); save.setForeground(Color.WHITE);
        reset.addActionListener(e -> { address.setText(SetupConfig.savedValue("SMTP_USERNAME")); password.setText(""); status.setText("Changes reset."); });
        java.util.function.Consumer<Boolean> run = commit -> {
            String email = address.getText().trim(); char[] chars = password.getPassword();
            String entered = new String(chars).replaceAll("\\s+", ""); Arrays.fill(chars, '\0');
            address.setEnabled(false); password.setEnabled(false); test.setEnabled(false); save.setEnabled(false); reset.setEnabled(false);
            root.putClientProperty(StaffUiTheme.BUSY,true); status.setText("Checking Gmail authentication...");
            new SwingWorker<Void,Void>() {
                protected Void doInBackground() throws Exception {
                    String secret = entered.isEmpty() ? SetupConfig.savedValue("SMTP_PASSWORD") : entered;
                    EmailConnectionCheck.test(email,secret); if(commit) SetupConfig.saveEmail(email,secret); return null;
                }
                protected void done() {
                    try { get(); if(commit) { password.setText(""); status.setText("Email settings verified and saved."); } else status.setText("Authentication successful. Test and save to apply."); }
                    catch(Exception ex) { status.setText("Verification failed. No changes applied."); JOptionPane.showMessageDialog(root,EmailConnectionCheck.describe(ex),"Email settings",JOptionPane.ERROR_MESSAGE); }
                    finally { address.setEnabled(true); password.setEnabled(true); test.setEnabled(true); save.setEnabled(true); reset.setEnabled(true); root.putClientProperty(StaffUiTheme.BUSY,false); }
                }
            }.execute();
        };
        test.addActionListener(e -> run.accept(false)); save.addActionListener(e -> run.accept(true));
        root.addHierarchyListener(e -> { if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED)!=0 && !root.isShowing()) { password.setText(""); address.setText(SetupConfig.savedValue("SMTP_USERNAME")); status.setText("Ready"); } });
        root.putClientProperty(StaffUiTheme.BUSY,false);
        return root;
    }
}
