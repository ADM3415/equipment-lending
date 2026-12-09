package org.example.equipmentlending.ui;

import org.example.equipmentlending.scanner.UsbConnectionManager;

import javax.swing.*;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StaffScannerPanel extends JPanel {

    private final JLabel status = new JLabel("Scanner stopped");
    private final JLabel lastScan = new JLabel("No scans received");
    private final JLabel scanCount = new JLabel("0");
    private final JLabel lastTime = new JLabel("-");

    private final JButton startButton =
        new JButton("Start scanner");

    private final JButton stopButton =
        new JButton("Stop scanner");

    private final ExecutorService lifecycle =
        Executors.newSingleThreadExecutor();

    private UsbConnectionManager manager;

    private final JButton openAppButton =
        new JButton("Open scanner app");

    private boolean usbReady;
    private boolean launchingApp;

    private boolean active;
    private boolean transitioning;
    private boolean closed;

    private long generation;
    private int received;

    private java.util.function.Consumer<String> scanListener =
        value -> {};

    public void setScanListener(
        java.util.function.Consumer<String> listener
    ) {
        scanListener = java.util.Objects.requireNonNull(listener);
    }

    public StaffScannerPanel() {

        super(new BorderLayout(0, 12));

        setBorder(
            BorderFactory.createEmptyBorder(16, 20, 16, 20)
        );

        add(
            StaffUiTheme.heading(
                "SCANNER",
                "Scanner Companion",
                "Connect an Android phone as an equipment scanner."
            ),
            BorderLayout.NORTH
        );

        JPanel body = new JPanel();

        body.setLayout(
            new BoxLayout(body, BoxLayout.Y_AXIS)
        );

        JPanel connection = new JPanel(
            new BorderLayout(0, 12)
        );

        connection.setBorder(
            StaffUiTheme.cardBorder(16)
        );

        connection.add(
            new JLabel("USB CONNECTION"),
            BorderLayout.NORTH
        );

        status.setFont(
            status.getFont().deriveFont(Font.BOLD, 17f)
        );

        status.setForeground(new Color(0x64748B));

        connection.add(status, BorderLayout.CENTER);

        JPanel controls = new JPanel(
            new FlowLayout(FlowLayout.LEFT, 8, 0)
        );

        controls.add(startButton);
        controls.add(stopButton);
        controls.add(openAppButton);

        connection.add(controls, BorderLayout.SOUTH);

        JPanel scans = new JPanel(
            new BorderLayout(0, 12)
        );

        scans.setBorder(
            StaffUiTheme.cardBorder(16)
        );

        scans.add(
            new JLabel("LAST RECEIVED SCAN"),
            BorderLayout.NORTH
        );

        lastScan.setFont(
            lastScan.getFont().deriveFont(Font.BOLD, 16f)
        );

        scans.add(lastScan, BorderLayout.CENTER);

        JPanel details = new JPanel(
            new GridLayout(2, 2, 8, 8)
        );

        details.add(new JLabel("Scans received"));
        details.add(scanCount);

        details.add(new JLabel("Last scan time"));
        details.add(lastTime);

        scans.add(details, BorderLayout.SOUTH);

        JPanel instructions = new JPanel(
            new BorderLayout()
        );

        instructions.setBorder(
            StaffUiTheme.cardBorder(16)
        );

        instructions.add(new JLabel(
            "<html><b>Connect your phone</b><br><br>" +
            "1. Enable USB debugging on your Android phone.<br>" +
            "2. Connect it using a USB data cable.<br>" +
            "3. Approve the debugging authorization prompt.<br>" +
            "4. Open Equipment Lending Scanner.<br>" +
            "5. Scan a QR code.<br><br>" +
            "USB forwarding is restored automatically " +
            "after reconnecting the cable.</html>"
        ));

        body.add(connection);
        body.add(Box.createVerticalStrut(12));
        body.add(scans);
        body.add(Box.createVerticalStrut(12));
        body.add(instructions);
        body.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(body);

        StaffUiTheme.cleanScroll(scroll, false);

        add(scroll, BorderLayout.CENTER);

        startButton.addActionListener(e -> start());
        stopButton.addActionListener(e -> stop());
        openAppButton.addActionListener(e -> openScannerApp());

        updateControls();
    }

    private void updateControls() {

        openAppButton.setEnabled(
            !closed && active && !transitioning &&
            usbReady && !launchingApp
        );

        startButton.setEnabled(
            !closed && !active && !transitioning
        );

        stopButton.setEnabled(
            !closed && active && !transitioning
        );
    }

    public void start() {

        if (closed || active || transitioning) {
            return;
        }

        active = true;
        usbReady = false;
        transitioning = true;

        final long session = ++generation;

        status.setText("Starting scanner...");
        status.setForeground(new Color(0xD97706));

        updateControls();

        lifecycle.submit(() -> {

            UsbConnectionManager candidate = null;

            try {

                String adb = System.getenv("SCANNER_ADB");

                if (adb == null || adb.isBlank()) {
                    adb = "adb";
                }

                candidate = new UsbConnectionManager(
                    adb,

                    message -> SwingUtilities.invokeLater(
                        () -> {
                            if (!closed && active &&
                                generation == session) {

                                updateStatus(message);
                            }
                        }
                    ),

                    value -> SwingUtilities.invokeLater(
                        () -> {
                            if (!closed && active &&
                                generation == session) {

                                receiveScan(value);
                            }
                        }
                    )
                );

                candidate.start();

                manager = candidate;

                SwingUtilities.invokeLater(() -> {

                    if (!closed && generation == session) {
                        transitioning = false;
                        updateControls();
                    }
                });

            } catch (Exception ex) {

                if (candidate != null) {
                    candidate.close();
                }

                manager = null;

                SwingUtilities.invokeLater(() -> {

                    if (closed || generation != session) {
                        return;
                    }

                    active = false;
                    transitioning = false;

                    status.setText("Unable to start scanner");
                    status.setForeground(new Color(0xDC2626));
                    status.setToolTipText(ex.getMessage());

                    updateControls();
                });
            }
        });
    }

    public void stop() {

        if (closed || !active || transitioning) {
            return;
        }

        active = false;
        transitioning = true;

        ++generation;

        status.setText("Stopping scanner...");
        status.setForeground(new Color(0xD97706));

        updateControls();

        lifecycle.submit(() -> {

            try {
                closeManager();
            } finally {
                SwingUtilities.invokeLater(() -> {

                    if (closed) {
                        return;
                    }

                    transitioning = false;

                    status.setText("Scanner stopped");
                    status.setForeground(new Color(0x64748B));

                    updateControls();
                });
            }
        });
    }

    private void updateStatus(String message) {

        usbReady = message.startsWith("USB forwarding ready");
        updateControls();

        status.setToolTipText(message);

        if (message.startsWith("USB forwarding ready")) {

            status.setText("USB forwarding ready");
            status.setForeground(new Color(0x059669));

        } else if (message.startsWith("Scanner setup failed")) {

            status.setText("Scanner setup failed - Stop/Start to retry");
            status.setForeground(new Color(0xDC2626));

        } else if (
            message.startsWith("Installing") ||
            message.startsWith("Updating") ||
            message.startsWith("Checking")
        ) {

            status.setText(message);
            status.setForeground(new Color(0xD97706));

        } else if (message.startsWith("Restoring")) {

            status.setText("Reconnecting automatically...");
            status.setForeground(new Color(0xD97706));

        } else if (message.contains("conflict")) {

            status.setText("USB forwarding conflict");
            status.setForeground(new Color(0xDC2626));

        } else if (message.startsWith("Waiting")) {

            status.setText("Waiting for authorized USB device");
            status.setForeground(new Color(0xD97706));

        } else {

            status.setText(message);
            status.setForeground(new Color(0x64748B));
        }
    }

    private void receiveScan(String value) {

        received++;

        // Disable Swing HTML interpretation for scanned text.
        lastScan.putClientProperty("html.disable", true);

        lastScan.setText(value);

        scanCount.setText(Integer.toString(received));

        scanListener.accept(value);

        lastTime.setText(
            LocalTime.now().format(
                DateTimeFormatter.ofPattern("HH:mm:ss")
            )
        );
    }

    private void openScannerApp() {

        if (closed || !active || transitioning ||
            !usbReady || launchingApp) {
            return;
        }

        launchingApp = true;

        openAppButton.setText("Opening...");
        updateControls();

        final long session = generation;

        lifecycle.submit(() -> {

            String failure = null;

            try {

                if (manager == null) {
                    throw new IllegalStateException(
                        "Scanner connection unavailable."
                    );
                }

                manager.openScannerApp();

            } catch (Exception ex) {

                failure = ex.getMessage();
            }

            final String error = failure;

            SwingUtilities.invokeLater(() -> {

                launchingApp = false;

                openAppButton.setText("Open scanner app");
                updateControls();

                if (closed || generation != session) {
                    return;
                }

                if (error != null) {

                    JOptionPane.showMessageDialog(
                        this,
                        "Unable to open scanner app:\n" + error,
                        "Scanner launch failed",
                        JOptionPane.ERROR_MESSAGE
                    );
                }
            });
        });
    }

    private void closeManager() {

        if (manager != null) {

            UsbConnectionManager old = manager;
            manager = null;

            old.close();
        }
    }

    public void shutdown(Runnable finished) {

        if (closed) {
            return;
        }

        closed = true;
        active = false;

        ++generation;

        updateControls();

        lifecycle.submit(() -> {

            try {
                closeManager();
            } finally {
                lifecycle.shutdown();
                SwingUtilities.invokeLater(finished);
            }
        });
    }
}