package org.example.equipmentlending.ui;

import org.example.equipmentlending.scanner.UsbConnectionManager;
import org.example.equipmentlending.scanner.BluetoothConnectionManager;
import com.fazecast.jSerialComm.SerialPort;
import java.util.prefs.Preferences;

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
        new JButton("Start USB");

    private final JButton stopButton =
        new JButton("Stop USB");

    private final ExecutorService lifecycle =
        Executors.newSingleThreadExecutor();

    private UsbConnectionManager manager;

    private final ExecutorService bluetoothLifecycle =
        Executors.newSingleThreadExecutor();
    private final Preferences bluetoothPreferences =
        Preferences.userNodeForPackage(StaffScannerPanel.class);
    private final JLabel bluetoothStatus = new JLabel("Bluetooth stopped");
    private final JLabel lastTransport = new JLabel("-");
    private final JComboBox<String> bluetoothPort = new JComboBox<>();
    private final JButton bluetoothStart = new JButton("Start Bluetooth");
    private final JButton bluetoothStop = new JButton("Stop Bluetooth");
    private final JButton bluetoothRefresh = new JButton("Refresh ports");
    private BluetoothConnectionManager bluetoothManager;
    private boolean bluetoothActive, bluetoothTransition, bluetoothRefreshing;
    private long bluetoothGeneration;
    private final Timer bluetoothRetry = new Timer(3000, e -> retryBluetooth());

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
            new GridLayout(3, 2, 8, 8)
        );

        details.add(new JLabel("Scans received"));
        details.add(scanCount);

        details.add(new JLabel("Last scan time"));
        details.add(lastTime);
        details.add(new JLabel("Transport"));
        details.add(lastTransport);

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
            "after reconnecting the cable.<br><br>" +
            "<b>Bluetooth:</b> Pair the phone in Windows, select its incoming " +
            "Bluetooth COM port above, start Bluetooth, then select this PC " +
            "in the Android scanner. USB debugging is not needed for wireless scans.</html>"
        ));

        body.add(connection);
        body.add(Box.createVerticalStrut(12));
        body.add(createBluetoothCard());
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

        bluetoothRetry.setRepeats(true);
        refreshBluetoothPorts();
        updateControls();
    }

    private void updateControls() {

        updateBluetoothControls();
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

                                receiveScan(value, "USB");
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

    private void receiveScan(String value, String transport) {

        received++;

        // Disable Swing HTML interpretation for scanned text.
        lastScan.putClientProperty("html.disable", true);

        lastScan.setText(value);

        scanCount.setText(Integer.toString(received));

        lastTransport.setText(transport);

        lastTime.setText(
            LocalTime.now().format(
                DateTimeFormatter.ofPattern("HH:mm:ss")
            )
        );
        scanListener.accept(value);
    }

    private JPanel createBluetoothCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBorder(StaffUiTheme.cardBorder(16));
        card.add(new JLabel("BLUETOOTH CONNECTION"), BorderLayout.NORTH);
        bluetoothStatus.setFont(bluetoothStatus.getFont().deriveFont(Font.BOLD, 17f));
        bluetoothStatus.putClientProperty("html.disable", true);
        card.add(bluetoothStatus, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bluetoothPort.setPrototypeDisplayValue("COM000");
        controls.add(new JLabel("Incoming port:"));
        controls.add(bluetoothPort);
        controls.add(bluetoothRefresh);
        controls.add(bluetoothStart);
        controls.add(bluetoothStop);
        card.add(controls, BorderLayout.SOUTH);
        bluetoothRefresh.addActionListener(e -> refreshBluetoothPorts());
        bluetoothStart.addActionListener(e -> startBluetooth());
        bluetoothStop.addActionListener(e -> stopBluetooth());
        return card;
    }

    private void updateBluetoothControls() {
        bluetoothPort.setEnabled(!closed && !bluetoothActive && !bluetoothTransition && !bluetoothRefreshing);
        bluetoothRefresh.setEnabled(bluetoothPort.isEnabled());
        bluetoothStart.setEnabled(bluetoothPort.isEnabled() && bluetoothPort.getSelectedItem() != null);
        bluetoothStop.setEnabled(!closed && bluetoothActive);
    }

    private void refreshBluetoothPorts() {
        if (closed || bluetoothActive || bluetoothTransition || bluetoothRefreshing) return;
        bluetoothRefreshing = true;
        String selected = (String) bluetoothPort.getSelectedItem();
        String preferred = selected != null ? selected : bluetoothPreferences.get("bluetoothPort", "");
        updateBluetoothControls();
        bluetoothLifecycle.submit(() -> {
            String[] ports;
            try {
                ports = java.util.Arrays.stream(SerialPort.getCommPorts())
                    .map(SerialPort::getSystemPortName)
                    .filter(name -> name.matches("(?i)COM[1-9][0-9]*"))
                    .distinct().sorted().toArray(String[]::new);
            } catch (Exception | LinkageError ex) {
                ports = new String[0];
            }
            final String[] found = ports;
            SwingUtilities.invokeLater(() -> {
                if (closed) return;
                bluetoothRefreshing = false;
                bluetoothPort.setModel(new DefaultComboBoxModel<>(found));
                bluetoothPort.setSelectedIndex(-1);
                for (String name : found) {
                    if (name.equalsIgnoreCase(preferred)) bluetoothPort.setSelectedItem(name);
                }
                bluetoothStatus.setText(found.length == 0 ? "No serial ports found" : "Select the incoming Bluetooth COM port");
                updateBluetoothControls();
            });
        });
    }

    private void startBluetooth() {
        if (closed || bluetoothActive || bluetoothTransition || bluetoothRefreshing) return;
        String name = (String) bluetoothPort.getSelectedItem();
        if (name == null) return;
        bluetoothPreferences.put("bluetoothPort", name);
        bluetoothActive = true;
        bluetoothRetry.start();
        openBluetooth(name);
    }

    private void retryBluetooth() {
        if (closed || !bluetoothActive || bluetoothTransition) return;
        // The manager is accessed only by the lifecycle worker.
        String name = (String) bluetoothPort.getSelectedItem();
        if (name != null) openBluetooth(name);
    }

    private void openBluetooth(String name) {
        bluetoothTransition = true;
        updateBluetoothControls();
        final long session = bluetoothGeneration;
        bluetoothLifecycle.submit(() -> {
            try {
                if (bluetoothManager != null && bluetoothManager.isListening()) return;
                closeBluetoothManager();
                SwingUtilities.invokeLater(() -> {
                    if (validBluetoothSession(session)) setBluetoothStatus("Opening " + name + "...", false);
                });
                BluetoothConnectionManager candidate = new BluetoothConnectionManager(name,
                    message -> SwingUtilities.invokeLater(() -> {
                        if (validBluetoothSession(session)) {
                            boolean ready = message.startsWith("Bluetooth receiver ready") || message.startsWith("Bluetooth scan received");
                            setBluetoothStatus(message, ready);
                        }
                    }),
                    value -> SwingUtilities.invokeLater(() -> {
                        if (validBluetoothSession(session)) receiveScan(value, "Bluetooth");
                    }));
                bluetoothManager = candidate;
                candidate.start();
            } catch (Exception | LinkageError ex) {
                closeBluetoothManager();
                SwingUtilities.invokeLater(() -> {
                    if (validBluetoothSession(session)) setBluetoothStatus("Bluetooth unavailable - retrying: " + ex.getMessage(), false);
                });
            } finally {
                SwingUtilities.invokeLater(() -> {
                    if (validBluetoothSession(session)) {
                        bluetoothTransition = false;
                        updateBluetoothControls();
                    }
                });
            }
        });
    }

    private boolean validBluetoothSession(long session) {
        return !closed && bluetoothActive && bluetoothGeneration == session;
    }

    private void setBluetoothStatus(String message, boolean ready) {
        bluetoothStatus.setText(message);
        bluetoothStatus.setToolTipText(message);
        bluetoothStatus.setForeground(new Color(ready ? 0x059669 : 0xD97706));
    }

    private void stopBluetooth() {
        if (closed || !bluetoothActive) return;
        bluetoothActive = false;
        bluetoothRetry.stop();
        ++bluetoothGeneration;
        bluetoothTransition = true;
        setBluetoothStatus("Stopping Bluetooth...", false);
        updateBluetoothControls();
        bluetoothLifecycle.submit(() -> {
            try { closeBluetoothManager(); }
            finally {
                SwingUtilities.invokeLater(() -> {
                    if (closed) return;
                    bluetoothTransition = false;
                    bluetoothStatus.setText("Bluetooth stopped");
                    bluetoothStatus.setForeground(new Color(0x64748B));
                    updateBluetoothControls();
                });
            }
        });
    }

    private void closeBluetoothManager() {
        if (bluetoothManager != null) {
            BluetoothConnectionManager old = bluetoothManager;
            bluetoothManager = null;
            old.close();
        }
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
        bluetoothActive = false;
        bluetoothRetry.stop();
        ++bluetoothGeneration;
        active = false;

        ++generation;

        updateControls();

        java.util.concurrent.atomic.AtomicInteger remaining =
            new java.util.concurrent.atomic.AtomicInteger(2);
        Runnable completed = () -> {
            if (remaining.decrementAndGet() == 0) SwingUtilities.invokeLater(finished);
        };
        bluetoothLifecycle.submit(() -> {
            try { closeBluetoothManager(); }
            finally { bluetoothLifecycle.shutdown(); completed.run(); }
        });
        lifecycle.submit(() -> {
            try { closeManager(); }
            finally { lifecycle.shutdown(); completed.run(); }
        });
    }
}