package org.example.equipmentlending.scanner;

import com.fazecast.jSerialComm.SerialPort;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.util.Objects;
import java.util.function.Consumer;

public final class BluetoothConnectionManager
    implements AutoCloseable {

    private final String portName;
    private final Consumer<String> statusListener;
    private final Consumer<String> scanListener;

    private volatile boolean running;
    private volatile SerialPort port;

    private Thread receiver;

    public BluetoothConnectionManager(
        String portName,
        Consumer<String> statusListener,
        Consumer<String> scanListener
    ) {

        if (portName == null ||
            !portName.matches("(?i)COM[1-9][0-9]*")) {

            throw new IllegalArgumentException(
                "Invalid Bluetooth COM port."
            );
        }

        this.portName = portName.toUpperCase();
        this.statusListener =
            Objects.requireNonNull(statusListener);
        this.scanListener =
            Objects.requireNonNull(scanListener);
    }

    public synchronized void start() throws IOException {

        if (running) return;

        if (receiver != null && receiver.isAlive()) {
            throw new IOException(
                "Previous receiver is still stopping."
            );
        }

        SerialPort candidate =
            SerialPort.getCommPort(portName);

        candidate.setComPortParameters(
            9600,
            8,
            SerialPort.ONE_STOP_BIT,
            SerialPort.NO_PARITY
        );

        candidate.setFlowControl(
            SerialPort.FLOW_CONTROL_DISABLED
        );

        candidate.setComPortTimeouts(
            SerialPort.TIMEOUT_READ_SEMI_BLOCKING |
            SerialPort.TIMEOUT_WRITE_BLOCKING,
            1000,
            3000
        );

        if (!candidate.openPort()) {
            throw new IOException(
                "Could not open Bluetooth port " + portName
            );
        }

        port = candidate;
        running = true;

        receiver = new Thread(
            () -> receiveLoop(candidate),
            "bluetooth-scanner-" + portName
        );

        receiver.setDaemon(true);
        receiver.start();
    }

    public boolean isListening() {
        SerialPort current = port;

        return running &&
            current != null &&
            current.isOpen();
    }

    public String getPortName() {
        return portName;
    }

    private void receiveLoop(SerialPort current) {

        ByteArrayOutputStream frame =
            new ByteArrayOutputStream();

        byte[] buffer = new byte[256];

        boolean overflow = false;

        long lastByteTime = 0;

        try {

            status("Bluetooth receiver ready on " + portName);

            while (running && current.isOpen()) {

                int count = current.readBytes(
                    buffer, buffer.length
                );

                if (!running) break;

                if (count < 0) {
                    throw new IOException(
                        "Bluetooth serial read failed."
                    );
                }

                if (count == 0) {

                    if (lastByteTime != 0 &&
                        System.nanoTime() - lastByteTime
                            > 3_000_000_000L) {

                        frame.reset();
                        overflow = false;
                        lastByteTime = 0;
                    }

                    continue;
                }

                lastByteTime = System.nanoTime();

                for (int i = 0; i < count; i++) {

                    if (!running) break;

                    int value = buffer[i] & 0xff;

                    if (value == '\n') {

                        if (overflow) {
                            reply(current, "ERROR");
                            status("Rejected oversized scan.");
                        } else {
                            processFrame(
                                current,
                                frame.toByteArray()
                            );
                        }

                        frame.reset();
                        overflow = false;
                        lastByteTime = 0;

                    } else if (!overflow) {

                        if (frame.size() >= 1024) {

                            overflow = true;
                            frame.reset();

                        } else {

                            frame.write(value);
                        }
                    }
                }
            }

        } catch (Exception e) {

            if (running) {
                status(
                    "Bluetooth connection error: " +
                    e.getMessage()
                );
            }

        } finally {

            running = false;
            current.closePort();
            status("Bluetooth receiver stopped.");
        }
    }

    private void processFrame(
        SerialPort current,
        byte[] bytes
    ) throws IOException {

        String value;

        try {

            value = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();

        } catch (Exception e) {

            reply(current, "ERROR");
            status("Rejected invalid UTF-8 scan.");
            return;
        }

        if (value.endsWith("\r")) {
            value = value.substring(
                0, value.length() - 1
            );
        }

        if (value.isBlank() ||
            value.length() > 256 ||
            value.chars().anyMatch(Character::isISOControl)) {

            reply(current, "ERROR");
            status("Rejected invalid scan.");
            return;
        }

        try {

            scanListener.accept(value);

        } catch (RuntimeException e) {

            reply(current, "ERROR");
            status("Scan callback failed.");
            return;
        }

        reply(current, "OK");

        status(
            "Bluetooth scan received on " + portName
        );
    }

    private void reply(
        SerialPort current,
        String message
    ) throws IOException {

        byte[] bytes = (message + "\n")
            .getBytes(StandardCharsets.UTF_8);

        int written = current.writeBytes(
            bytes, bytes.length
        );

        if (written != bytes.length) {
            throw new IOException(
                "Bluetooth acknowledgement failed."
            );
        }
    }

    private void status(String message) {

        try {
            statusListener.accept(message);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public synchronized void close() {

        running = false;

        SerialPort current = port;

        if (current != null) {
            current.closePort();
        }

        Thread worker = receiver;

        if (worker != null &&
            worker != Thread.currentThread()) {

            worker.interrupt();

            try {
                worker.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}