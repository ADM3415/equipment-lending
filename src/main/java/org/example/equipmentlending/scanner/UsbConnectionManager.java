package org.example.equipmentlending.scanner;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class UsbConnectionManager
        implements AutoCloseable {

    private static final String PHONE_PORT = "tcp:8765";
    private static final int PC_PORT = 28765;

    private final String adbPath;

    private final Consumer<String> statusListener;
    private final Consumer<String> scanListener;

    private final ScheduledExecutorService monitor =
        Executors.newSingleThreadScheduledExecutor();

    private final ExecutorService receiver =
        Executors.newSingleThreadExecutor();

    private ServerSocket server;

    private volatile boolean running;
    private boolean started;

    private volatile String connectedDevice;
    private volatile String forwardingDevice;

    private String setupSession;
    private boolean setupReady;
    private String previousStatus = "";

    public UsbConnectionManager(
        String adbPath,
        Consumer<String> statusListener,
        Consumer<String> scanListener
    ) {
        this.adbPath = adbPath;
        this.statusListener = statusListener;
        this.scanListener = scanListener;
    }

    public synchronized void start() throws IOException {

        if (started) {
            throw new IllegalStateException(
                "Connection manager already started."
            );
        }

        server = new ServerSocket();

        server.bind(new InetSocketAddress(
            InetAddress.getByName("127.0.0.1"), PC_PORT
        ));

        started = true;
        running = true;

        status("Receiver started on PC port " +
            server.getLocalPort());

        receiver.submit(this::receiveLoop);

        monitor.scheduleWithFixedDelay(
            this::checkConnection,
            0, 2, TimeUnit.SECONDS
        );
    }

    private String deviceSession(String serial)
        throws Exception {

        String devices = adb("devices", "-l");

        for (String line : devices.split("\\R")) {

            String[] parts = line.trim().split("\\s+");

            if (parts.length < 2 ||
                !serial.equals(parts[0]) ||
                !"device".equals(parts[1])) {
                continue;
            }

            for (String part : parts) {

                if (part.startsWith("transport_id:")) {
                    return serial + ":" + part;
                }
            }

            return serial;
        }

        throw new IOException(
            "USB device disconnected."
        );
    }

    private boolean prepareScanner(
        String serial
    ) throws Exception {

        String session = deviceSession(serial);

        if (session.equals(setupSession)) {
            return setupReady;
        }

        setupSession = session;
        setupReady = false;
        connectedDevice = null;

        try {

            ScannerApkInstaller installer =
                new ScannerApkInstaller(adbPath);

            installer.ensureInstalled(
                serial,
                message -> {
                    if (running) {
                        status(message);
                    }
                }
            );

            if (!running) {
                return false;
            }

            if (!session.equals(deviceSession(serial))) {
                setupSession = null;
                return false;
            }

            setupReady = true;

            status("Scanner application ready");

            return true;

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            setupSession = null;

            return false;

        } catch (Exception ex) {

            if (running) {

                status(
                    "Scanner setup failed: " +
                    ex.getMessage()
                );
            }

            return false;
        }
    }

    private void checkConnection() {

        if (!running) {
            return;
        }

        try {
            String serial = adb(
                "-d", "get-serialno"
            ).trim();

            String state = adb(
                "-s", serial, "get-state"
            ).trim();

            if (!"device".equals(state)) {
                connectedDevice = null;
                setupSession = null;
                setupReady = false;
                status("Waiting for authorized Android device");
                return;
            }

            if (!prepareScanner(serial) || !running) {
                return;
            }

            String target = "tcp:" + server.getLocalPort();

            String mappings = adb(
                "-s", serial, "reverse", "--list"
            );

            boolean correctMapping = false;
            boolean conflictingMapping = false;

            for (String line : mappings.split("\\R")) {

                String[] parts = line.trim().split("\\s+");

                if (parts.length < 2) {
                    continue;
                }

                String remote = parts[parts.length - 2];
                String local = parts[parts.length - 1];

                if (PHONE_PORT.equals(remote)) {
                    if (target.equals(local)) {
                        correctMapping = true;
                    } else {
                        conflictingMapping = true;
                    }
                }
            }

            if (conflictingMapping) {
                connectedDevice = null;
                status("Scanner forwarding conflict on phone");
                return;
            }

            if (!running) {
                return;
            }

            forwardingDevice = serial;

            if (!correctMapping) {

                connectedDevice = null;

                status("Restoring USB connection...");

                adb(
                    "-s", serial,
                    "reverse", "--no-rebind",
                    PHONE_PORT, target
                );
            }

            forwardingDevice = serial;

            if (!running) {
                return;
            }

            connectedDevice = serial;

            status("USB forwarding ready: " + serial);

        } catch (Exception e) {

            connectedDevice = null;

            if (running) {
                setupSession = null;
                setupReady = false;
                status("Waiting for USB device: " +
                    e.getMessage());
            }
        }
    }

    private String adb(String... args)
        throws IOException, InterruptedException {

        List<String> command = new ArrayList<>();

        command.add(adbPath);
        command.addAll(Arrays.asList(args));

        Process process = new ProcessBuilder(command)
            .redirectErrorStream(true)
            .start();

        try {
            if (!process.waitFor(5, TimeUnit.SECONDS)) {

                process.destroyForcibly();

                throw new IOException(
                    "ADB command timed out."
                );
            }

            String output = new String(
                process.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8
            ).trim();

            if (process.exitValue() != 0) {
                throw new IOException(output);
            }

            return output;

        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private void receiveLoop() {

        while (running) {

            try (Socket client = server.accept()) {

                client.setSoTimeout(5000);

                InputStream input = client.getInputStream();
                OutputStream output = client.getOutputStream();

                String value = readIdentifier(input);

                if (value == null ||
                    connectedDevice == null) {

                    output.write(
                        "ERROR\n".getBytes(
                            StandardCharsets.UTF_8
                        )
                    );

                    output.flush();
                    continue;
                }

                scanListener.accept(value);

                output.write(
                    "OK\n".getBytes(
                        StandardCharsets.UTF_8
                    )
                );

                output.flush();

            } catch (Exception e) {

                if (running) {
                    System.err.println(
                        "Scanner receiver: " + e.getMessage()
                    );
                }
            }
        }
    }

    private String readIdentifier(InputStream input)
        throws IOException {

        ByteArrayOutputStream buffer =
            new ByteArrayOutputStream();

        while (true) {

            int value = input.read();

            if (value == -1) {
                return null;
            }

            if (value == '\n') {
                break;
            }

            if (buffer.size() >= 1024) {
                return null;
            }

            buffer.write(value);
        }

        String result = buffer.toString(
            StandardCharsets.UTF_8
        );

        if (result.endsWith("\r")) {
            result = result.substring(
                0, result.length() - 1
            );
        }

        if (result.isBlank() ||
            result.length() > 256 ||
            result.codePoints().anyMatch(
                Character::isISOControl
            )) {
            return null;
        }

        return result;
    }

    private synchronized void status(String value) {

        if (!value.equals(previousStatus)) {

            previousStatus = value;
            statusListener.accept(value);
        }
    }

    public void openScannerApp() throws Exception {

        String serial = connectedDevice;

        if (!running || serial == null) {
            throw new IllegalStateException(
                "No connected scanner device."
            );
        }

        String result = adb(
            "-s", serial,
            "shell", "am", "start", "-W",
            "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER",
            "-n",
            "org.example.equipmentlending.scanner/.MainActivity"
        );

        if (result.contains("Error") ||
            result.contains("Exception") ||
            result.contains("Status: timeout")) {

            throw new IOException(result);
        }
    }

    public boolean isConnected() {
        return connectedDevice != null;
    }

    public int getLocalPort() {
        return server.getLocalPort();
    }

    @Override
    public void close() {

        running = false;

        monitor.shutdownNow();

        try {
            monitor.awaitTermination(
                25, TimeUnit.SECONDS
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        String serial = forwardingDevice;
        forwardingDevice = null;
        connectedDevice = null;

        if (serial != null && server != null) {

            try {
                String target =
                    "tcp:" + server.getLocalPort();

                String mappings = adb(
                    "-s", serial, "reverse", "--list"
                );

                for (String line : mappings.split("\\R")) {

                    String[] parts =
                        line.trim().split("\\s+");

                    if (parts.length >= 2 &&
                        PHONE_PORT.equals(
                            parts[parts.length - 2]
                        ) &&
                        target.equals(
                            parts[parts.length - 1]
                        )) {

                        adb(
                            "-s", serial,
                            "reverse", "--remove",
                            PHONE_PORT
                        );

                        break;
                    }
                }

            } catch (Exception ignored) {
                // Device may already be disconnected.
            }
        }

        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
        }

        receiver.shutdownNow();
    }
}