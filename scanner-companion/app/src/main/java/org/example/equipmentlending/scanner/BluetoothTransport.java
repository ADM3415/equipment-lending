package org.example.equipmentlending.scanner;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

final class BluetoothTransport implements AutoCloseable {

    private static final UUID SPP_UUID = UUID.fromString(
        "00001101-0000-1000-8000-00805F9B34FB"
    );

    private static final int TIMEOUT_SECONDS = 15;

    private final ScheduledExecutorService scheduler =
        Executors.newSingleThreadScheduledExecutor();

    private final Object lock = new Object();

    private BluetoothSocket activeSocket;
    private boolean closed;

    public boolean send(
        BluetoothDevice device,
        String identifier
    ) throws IOException {

        if (device == null) {
            throw new IOException("No Bluetooth computer selected.");
        }

        if (identifier == null ||
            identifier.isBlank() ||
            identifier.length() > 256 ||
            identifier.contains("\n") ||
            identifier.contains("\r")) {

            throw new IOException("Invalid scan identifier.");
        }

        BluetoothSocket socket;
        ScheduledFuture<?> timeout;

        synchronized (lock) {

            if (closed) {
                throw new IOException("Bluetooth transport is closed.");
            }

            if (activeSocket != null) {
                throw new IOException("Transmission already in progress.");
            }

            socket = device.createRfcommSocketToServiceRecord(
                SPP_UUID
            );

            activeSocket = socket;

            timeout = scheduler.schedule(
                () -> closeQuietly(socket),
                TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            );
        }

        try {
            socket.connect();

            OutputStream output = socket.getOutputStream();

            output.write(
                (identifier + "\n").getBytes(
                    StandardCharsets.UTF_8
                )
            );

            output.flush();

            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    socket.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            StringBuilder response = new StringBuilder();

            int character;

            while ((character = reader.read()) != -1) {

                if (character == '\n') {
                    return "OK".equals(
                        response.toString().trim()
                    );
                }

                if (response.length() >= 32) {
                    throw new IOException(
                        "Invalid acknowledgement."
                    );
                }

                response.append((char) character);
            }

            return false;

        } finally {

            timeout.cancel(false);

            closeQuietly(socket);

            synchronized (lock) {
                if (activeSocket == socket) {
                    activeSocket = null;
                }
            }
        }
    }

    private static void closeQuietly(
        BluetoothSocket socket
    ) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    @Override
    public void close() {

        synchronized (lock) {

            if (closed) {
                return;
            }

            closed = true;

            closeQuietly(activeSocket);
            activeSocket = null;

            scheduler.shutdownNow();
        }
    }
}