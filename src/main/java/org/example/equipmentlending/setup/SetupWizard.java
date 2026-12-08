package org.example.equipmentlending.setup;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import java.util.Properties;
import java.util.concurrent.ExecutionException;

/** One independent, taskbar-visible frame. All database work runs off the EDT. */
public final class SetupWizard {
    private static final String[] STEPS = {"Welcome", "Database", "Email", "Configure", "Finish"};
    private final JFrame frame = new JFrame("Equipment Lending Setup");
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel[] stepLabels = new JLabel[STEPS.length];
    private final JButton back = new JButton("< Back"), next = new JButton("Next >"), cancel = new JButton("Cancel");
    private final JRadioButton existing = new JRadioButton("Connect to an existing database", true), create = new JRadioButton("Create a new local database");
    private final JTextField host = new JTextField("localhost"), port = new JTextField("3306"), db = new JTextField("equipment_lending"), user = new JTextField("equipment_app"), email = new JTextField();
    private final JPasswordField password = new JPasswordField(), smtp = new JPasswordField();
    private final JCheckBox skip = new JCheckBox("Skip email configuration", true), launch = new JCheckBox("Launch Equipment Lending", true);
    private final JLabel accountLabel = new JLabel("Database account"), status = new JLabel("Ready to configure");
    private final JTextArea review = new JTextArea(8, 32);
    private final JProgressBar progress = new JProgressBar();
    private final Runnable onFinish;
    private int step;
    private boolean busy, completed;
    private Properties prepared;
    private SetupWizard(Runnable onFinish) { this.onFinish = onFinish; }
    public static void open(Runnable onFinish) {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> open(onFinish)); return; }
        new SetupWizard(onFinish).show();
    }
    private void show() {
        frame.setType(Window.Type.NORMAL);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        AppBrand.apply(frame);
        frame.addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { cancel(); } });
        JPanel root = new JPanel(new BorderLayout());
        JPanel rail = new JPanel(); rail.setLayout(new BoxLayout(rail, BoxLayout.Y_AXIS)); rail.setBackground(new Color(0x14283D)); rail.setBorder(BorderFactory.createEmptyBorder(24,20,20,20)); rail.setPreferredSize(new Dimension(198, 0));
        var logo = AppBrand.image();
        if (logo != null) { JLabel mark = new JLabel(new ImageIcon(logo.getScaledInstance(64,64,Image.SCALE_SMOOTH))); mark.setAlignmentX(Component.LEFT_ALIGNMENT); rail.add(mark); }
        rail.add(Box.createVerticalStrut(12)); JLabel brand = new JLabel("Equipment Lending"); brand.setForeground(Color.WHITE); brand.setFont(brand.getFont().deriveFont(Font.BOLD,15f)); brand.setAlignmentX(Component.LEFT_ALIGNMENT); rail.add(brand); rail.add(Box.createVerticalStrut(28));
        for (int i=0;i<STEPS.length;i++) { stepLabels[i]=new JLabel(); stepLabels[i].setAlignmentX(Component.LEFT_ALIGNMENT); rail.add(stepLabels[i]); rail.add(Box.createVerticalStrut(16)); }
        root.add(rail,BorderLayout.WEST);
        content.add(page("Welcome to Equipment Lending Setup", "This wizard configures the database and optional invoice email for this Windows user.", welcome()),"0");
        content.add(page("Database connection", "Choose an existing database or initialize a new local database.", database()),"1");
        content.add(page("Invoice email", "Email is optional. You can configure Gmail with a Google app password.", mail()),"2");
        content.add(page("Ready to configure", "Review the configuration before continuing.", configuration()),"3");
        content.add(page("Completing Equipment Lending Setup", "Your database connection was verified and Windows-protected settings were saved.", finishPage()),"4");
        root.add(content,BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,10)); buttons.setBorder(BorderFactory.createMatteBorder(1,0,0,0,UIManager.getColor("Component.borderColor") != null ? UIManager.getColor("Component.borderColor") : Color.GRAY)); buttons.add(back);buttons.add(next);buttons.add(cancel);root.add(buttons,BorderLayout.SOUTH);
        back.addActionListener(e -> go(step-1)); next.addActionListener(e -> advance()); cancel.addActionListener(e -> cancel());
        frame.setContentPane(root); frame.getRootPane().setDefaultButton(next);
        frame.setMinimumSize(new Dimension(650,460)); frame.pack(); frame.setSize(Math.max(780,frame.getWidth()),Math.max(530,frame.getHeight())); frame.setLocationRelativeTo(null);
        go(0); frame.setVisible(true); frame.setState(Frame.NORMAL); frame.toFront(); frame.requestFocus();
    }
    private JPanel page(String title,String subtitle,JComponent body) {
        JPanel p=new JPanel(new BorderLayout(0,18));p.setBorder(BorderFactory.createEmptyBorder(26,26,20,26));
        JPanel head=new JPanel();head.setLayout(new BoxLayout(head,BoxLayout.Y_AXIS)); JLabel h=new JLabel(title);h.setFont(h.getFont().deriveFont(Font.BOLD,21f));h.setAlignmentX(Component.LEFT_ALIGNMENT);head.add(h);head.add(Box.createVerticalStrut(10)); JLabel sub=new JLabel("<html><body style='width:420px'>"+subtitle+"</body></html>");sub.setAlignmentX(Component.LEFT_ALIGNMENT);head.add(sub);p.add(head,BorderLayout.NORTH);p.add(body,BorderLayout.CENTER);return p;
    }
    private JPanel welcome() {
        JPanel p=vertical();
        p.add(new JLabel("Before you begin")); p.add(Box.createVerticalStrut(8));
        p.add(new JLabel("<html>Use an existing MySQL 8.4 server, or install one below.<br>New database setup needs a MySQL administrator.<br>Existing records will not be overwritten.</html>"));
        JButton install=new JButton("Install MySQL Server");
        JButton check=new JButton("Check local server (port 3306)");
        JButton config=new JButton("Open MySQL Configurator");
        JButton help=new JButton("Official MySQL download / instructions");
        JLabel state=new JLabel("Check your server before continuing.");
        for(JButton button:new JButton[]{check,install,config,help}) {button.setAlignmentX(Component.LEFT_ALIGNMENT); p.add(Box.createVerticalStrut(5));p.add(button);}
        p.add(Box.createVerticalStrut(8));p.add(state);
        check.addActionListener(e->{check.setEnabled(false); new SwingWorker<Boolean,Void>(){protected Boolean doInBackground(){return MySqlPrerequisite.listening(3306);}protected void done(){check.setEnabled(true);try{state.setText(get()?"Port 3306 is reachable; credentials will be checked later.":"No local listener on port 3306.");}catch(Exception ex){state.setText("Unable to check local port.");}}}.execute();});
        install.addActionListener(e->{
            if(JOptionPane.showConfirmDialog(frame,"Download and install MySQL 8.4 using Windows Package Manager?\nInternet access, Windows administrator approval and MySQL configuration may be required.\nAn existing installation will not be upgraded or reconfigured by this wizard.","Install MySQL",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
            busy=true;buttons();install.setEnabled(false);check.setEnabled(false);config.setEnabled(false);state.setText("MySQL installation in progress; follow Windows prompts…");
            new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return MySqlPrerequisite.install();}protected void done(){busy=false;buttons();install.setEnabled(true);check.setEnabled(true);config.setEnabled(true);try{message(get());state.setText("Check the local server before continuing.");}catch(Exception ex){Throwable cause=ex instanceof ExecutionException?ex.getCause():ex;message(cause.getMessage());state.setText("Installation not confirmed.");}}}.execute();
        });
        config.addActionListener(e->{var path=MySqlPrerequisite.configurator();if(path.isEmpty()){message("Open MySQL Configurator from the Windows Start menu, or use the official MySQL instructions.");return;}try{Desktop.getDesktop().open(path.get().toFile());}catch(Exception ex){message("Open MySQL Configurator from Start, using Run as administrator if necessary.");}});
        help.addActionListener(e->{try{Desktop.getDesktop().browse(java.net.URI.create("https://dev.mysql.com/downloads/mysql/8.4.html"));}catch(Exception ex){message("Visit dev.mysql.com/downloads/mysql/ and choose MySQL 8.4 LTS for Windows.");}});
        return p;
    }
    private JPanel database() { JPanel p=vertical();ButtonGroup g=new ButtonGroup();g.add(existing);g.add(create);p.add(existing);p.add(create);p.add(Box.createVerticalStrut(12)); JPanel f=new JPanel(new GridLayout(0,2,10,8));row(f,new JLabel("MySQL host"),host);row(f,new JLabel("Port"),port);row(f,new JLabel("Database name"),db);row(f,accountLabel,user);row(f,new JLabel("Password"),password);p.add(f);p.add(Box.createVerticalStrut(10));p.add(new JLabel("<html>New database mode creates a dedicated app account.<br>For an existing database, use its provisioned app account.</html>"));existing.addActionListener(e->mode(false));create.addActionListener(e->mode(true));return p; }
    private void mode(boolean isCreate) { host.setEditable(!isCreate);if(isCreate)host.setText("localhost");user.setText(isCreate?"root":"equipment_app");password.setText("");accountLabel.setText(isCreate?"Setup administrator":"Database account"); }
    private JPanel mail() { JPanel p=vertical();p.add(skip);p.add(Box.createVerticalStrut(12));JPanel f=new JPanel(new GridLayout(0,2,10,8));row(f,new JLabel("Gmail address"),email);row(f,new JLabel("Google app password"),smtp);p.add(f);email.setEnabled(false);smtp.setEnabled(false);skip.addActionListener(e->{email.setEnabled(!skip.isSelected());smtp.setEnabled(!skip.isSelected());});p.add(Box.createVerticalStrut(12));p.add(new JLabel("Gmail authentication is checked before continuing."));return p; }
    private JPanel configuration() { JPanel p=vertical();review.setEditable(false);review.setLineWrap(true);review.setWrapStyleWord(true);p.add(new JScrollPane(review));p.add(Box.createVerticalStrut(14));p.add(status);p.add(Box.createVerticalStrut(8));progress.setStringPainted(true);progress.setString("Not started");p.add(progress);return p; }
    private JPanel finishPage() {
        JPanel p=vertical();p.add(new JLabel("<html>Database setup is complete.<br>Choose how to populate your records. You can also use Manage Records later.</html>"));p.add(Box.createVerticalStrut(10));
        JButton manage=new JButton("Import CSV / add records"), demo=new JButton("Load fictional demo records");p.add(manage);p.add(Box.createVerticalStrut(6));p.add(demo);p.add(Box.createVerticalStrut(12));p.add(launch);
        manage.addActionListener(e->{var panel=new org.example.equipmentlending.ui.StaffManageRecordsPanel();JDialog dialog=new JDialog(frame,"Initial records",true);dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);dialog.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(!Boolean.TRUE.equals(panel.getClientProperty("workflowBusy")))dialog.dispose();}});AppBrand.apply(dialog);dialog.setContentPane(panel);dialog.setSize(760,550);dialog.setLocationRelativeTo(frame);panel.onShown();dialog.setVisible(true);});
        demo.addActionListener(e->{if(JOptionPane.showConfirmDialog(frame,"Create fictional demo records in an EMPTY database? No real records will be overwritten.","Demo records",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;busy=true;buttons();manage.setEnabled(false);demo.setEnabled(false);new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{new org.example.equipmentlending.repository.JdbcRecordManagementRepository().demo();return null;}protected void done(){busy=false;buttons();manage.setEnabled(true);demo.setEnabled(true);try{get();message("Demo records created. Replace the fictional student email before sending an invoice.");}catch(Exception ex){message("Demo data was not added. Database must be empty and writable.");}}}.execute();});
        p.add(Box.createVerticalStrut(10));p.add(new JLabel("<html>Finish without adding records to start empty.<br>Email authentication is verified if enabled.<br>To pin the installed app, right-click its Windows taskbar icon.</html>"));return p;
    }
    private static JPanel vertical(){JPanel p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
    private static void row(JPanel p,JLabel l,JComponent c){p.add(l);p.add(c);}
    private void go(int target) { if(busy||target<0||target>=STEPS.length)return;step=target;cards.show(content,Integer.toString(step));for(int i=0;i<STEPS.length;i++){stepLabels[i].setText((i<step?"✓  ":i==step?"●  ":"○  ")+STEPS[i]);stepLabels[i].setForeground(i==step?new Color(0x5EEAD4):new Color(0xCBD5E1));stepLabels[i].setFont(stepLabels[i].getFont().deriveFont(i==step?Font.BOLD:Font.PLAIN));}buttons(); }
    private void buttons(){back.setEnabled(!busy&&!completed&&step>0&&prepared==null);next.setEnabled(!busy);cancel.setEnabled(!busy);next.setText(step==4?"Finish":step==3?(prepared!=null?"Retry save":"Configure"):"Next >");cancel.setVisible(!completed);}
    private void advance() {
        if(busy)return;
        if(step==4){boolean start=launch.isSelected();frame.dispose();if(start)onFinish.run();return;}
        if(step==0 && Arrays.stream(new String[]{"DB_URL","DB_USERNAME","DB_PASSWORD","SMTP_USERNAME","SMTP_PASSWORD"}).anyMatch(k->System.getenv(k)!=null&&!System.getenv(k).isBlank())){message("Environment variables override saved settings. Launch setup from a session without the DB and SMTP variables.");return;}
        if(step==1){try{DatabaseSetup.url(host.getText().trim(),Integer.parseInt(port.getText().trim()),db.getText().trim());if(user.getText().trim().isEmpty()||password.getPassword().length==0)throw new IllegalArgumentException();}catch(IllegalArgumentException e){message("Enter a valid host, port, database name, account and password.");return;}}
        if(step==2){if(!skip.isSelected()&&(!email.getText().contains("@")||smtp.getPassword().length==0)){message("Enter both email credentials or select Skip email configuration.");return;}review.setText((create.isSelected()?"Create a NEW local database":"Connect to existing database")+"\nServer: "+host.getText().trim()+":"+port.getText().trim()+"\nDatabase: "+db.getText().trim()+"\nEmail: "+(skip.isSelected()?"Skipped":email.getText().trim())+"\n\nExisting records will not be overwritten. A failed initialization may leave a partial new database/account.");review.setCaretPosition(0);}
        if(step==2 && !skip.isSelected()) {
            final String address=email.getText().trim();
            char[] chars=smtp.getPassword();
            final String secret=new String(chars).replaceAll("\\s+", "");
            Arrays.fill(chars, '\0');
            busy=true;buttons();
            new SwingWorker<Void,Void>() {
                protected Void doInBackground() throws Exception {
                    EmailConnectionCheck.test(address,secret);return null;
                }
                protected void done() {
                    busy=false;buttons();
                    try { get();go(3); }
                    catch(Exception failure) { message(EmailConnectionCheck.describe(failure)); }
                }
            }.execute();return;
        }
        if(step==3){configure();return;}go(step+1);
    }
    private void configure(){
        final boolean make=create.isSelected();final String h=host.getText().trim(), name=db.getText().trim(), u=user.getText().trim(); final int p=Integer.parseInt(port.getText().trim());
        if(prepared==null&&make&&JOptionPane.showConfirmDialog(frame,"Create the new database "+name+" and a dedicated app account?","Confirm initialization",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        char[] chars=password.getPassword(); final String pw=new String(chars);Arrays.fill(chars,'\0');
        char[] mailChars=smtp.getPassword();final String secret=new String(mailChars).replace(" ","");Arrays.fill(mailChars,'\0');final String address=email.getText().trim();final boolean noEmail=skip.isSelected();final Properties prior=prepared;
        busy=true;buttons();progress.setIndeterminate(true);progress.setString("Working…");status.setText(prior==null?"Checking database and saving settings…":"Retrying protected settings storage…");
        new SwingWorker<Properties,Void>() {
            private Properties result=prior;
            @Override protected Properties doInBackground() throws Exception {
                if(result==null){String url=DatabaseSetup.url(h,p,name);if(make)result=DatabaseSetup.initialize(h,p,name,u,pw);else{DatabaseSetup.verify(url,u,pw);result=new Properties();result.setProperty("DB_URL",url);result.setProperty("DB_USERNAME",u);result.setProperty("DB_PASSWORD",pw);}if(!noEmail){result.setProperty("SMTP_USERNAME",address);result.setProperty("SMTP_PASSWORD",secret);}}
                SetupConfig.save(result);return result;
            }
            @Override protected void done(){busy=false;progress.setIndeterminate(false);try{get();completed=true;prepared=null;password.setText("");smtp.setText("");progress.setValue(100);progress.setString("Complete");go(4);}catch(Exception failure){prepared=result;progress.setValue(0);progress.setString("Not completed");Throwable cause=failure instanceof ExecutionException?failure.getCause():failure;status.setText(result==null?"Database setup failed":"Unable to save settings; retry is available");buttons();message(result!=null?"Database was verified but protected settings could not be saved. Retry save, or cancel. The database/account may already exist.":cause instanceof java.sql.SQLException migration && "EL001".equals(migration.getSQLState())?"This existing database requires migration 003_auto_loan_ids.sql. Ask the database administrator to apply it before retrying.":"Check MySQL availability, credentials, TLS and schema."+(cause instanceof java.sql.SQLException sql?" SQL state: "+sql.getSQLState():"")+(make?" Inspect any partial new database before retrying.":""));} }
        }.execute();
    }
    private void message(String text){JOptionPane.showMessageDialog(frame,text,"Equipment Lending Setup",JOptionPane.INFORMATION_MESSAGE);}
    private void cancel(){if(busy){message("Wait for the current configuration operation to finish.");return;}if(!completed&&JOptionPane.showConfirmDialog(frame,prepared!=null?"Cancel setup? The newly created database/account may remain.":"Cancel setup?","Equipment Lending Setup",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;password.setText("");smtp.setText("");frame.dispose();}
}
