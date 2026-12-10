package org.example.equipmentlending.scanner;

import android.Manifest;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.os.Build;
import java.util.ArrayList;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.net.Socket;
import java.net.InetSocketAddress;
import java.io.PrintWriter;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MainActivity extends ComponentActivity {

    private static final int NAVY = Color.rgb(20, 40, 61);
    private static final int TEAL = Color.rgb(94, 234, 212);
    private static final int RED = Color.rgb(248, 113, 113);

    private PreviewView previewView;
    private TextView status;
    private TextView lastScan;

    private Button nextButton;
    private Button flashButton;
    private Button connectionButton;

    private final BluetoothTransport bluetoothTransport =
        new BluetoothTransport();

    private boolean bluetoothMode = false;
    private boolean choosingConnection = false;

    private String computerAddress = "";
    private String computerName = "";

    private Camera camera;
    private ImageAnalysis analysis;
    private ProcessCameraProvider provider;

    private final BarcodeScanner scanner =
        BarcodeScanning.getClient();

    private boolean armed = true;
    private boolean sending = false;
    private boolean destroyed = false;
    private boolean analyzing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);

        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = createText(
            "Equipment Lending", 25, Color.WHITE
        );

        TextView subtitle = createText(
            "SCANNER COMPANION", 13, TEAL
        );

        status = createText(
            "Point camera at a QR code or barcode",
            16, Color.WHITE
        );

        status.setPadding(0, dp(12), 0, dp(12));

        previewView = new PreviewView(this);

        previewView.setImplementationMode(
            PreviewView.ImplementationMode.COMPATIBLE
        );

        previewView.setScaleType(
            PreviewView.ScaleType.FIT_CENTER
        );

        previewView.setBackgroundColor(Color.BLACK);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);

        flashButton = new Button(this);
        flashButton.setText("FLASH");
        flashButton.setEnabled(false);

        nextButton = new Button(this);
        nextButton.setText("NEXT SCAN");
        nextButton.setEnabled(false);

        controls.addView(
            flashButton,
            new LinearLayout.LayoutParams(0, -2, 1)
        );

        controls.addView(
            nextButton,
            new LinearLayout.LayoutParams(0, -2, 1)
        );

        lastScan = createText(
            "Last scan: none", 18, Color.WHITE
        );

        lastScan.setPadding(0, dp(12), 0, dp(12));
        lastScan.setMaxLines(3);

        flashButton.setOnClickListener(view -> {

            if (camera == null ||
                !camera.getCameraInfo().hasFlashUnit()) {
                return;
            }

            Integer state =
                camera.getCameraInfo().getTorchState().getValue();

            camera.getCameraControl().enableTorch(
                state == null || state == 0
            );
        });

        nextButton.setOnClickListener(view -> {
            armed = true;
            nextButton.setEnabled(false);

            status.setText("Ready to scan");
            status.setTextColor(Color.WHITE);
        });

        root.addView(title);
        root.addView(subtitle);

        bluetoothMode = getPreferences(MODE_PRIVATE)
            .getBoolean("bluetoothMode", false);

        computerAddress = getPreferences(MODE_PRIVATE)
            .getString("computerAddress", "");

        computerName = getPreferences(MODE_PRIVATE)
            .getString("computerName", "");

        connectionButton = new Button(this);

        updateConnectionButton();

        connectionButton.setOnClickListener(
            view -> chooseConnection()
        );

        root.addView(connectionButton);
        root.addView(status);

        root.addView(
            previewView,
            new LinearLayout.LayoutParams(-1, 0, 1)
        );

        root.addView(controls);
        root.addView(lastScan);

        final int padding = dp(16);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
            root, (view, insets) -> {

                androidx.core.graphics.Insets bars =
                    insets.getInsets(
                        androidx.core.view.WindowInsetsCompat.Type.systemBars()
                    );

                view.setPadding(
                    padding + bars.left,
                    padding + bars.top,
                    padding + bars.right,
                    padding + bars.bottom
                );

                return insets;
            }
        );

        setContentView(root);

        if (ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED) {

            startCamera();

        } else {
            requestPermissions(
                new String[]{Manifest.permission.CAMERA}, 100
            );
        }
    }

    private void updateConnectionButton() {

        connectionButton.setText(
            bluetoothMode
                ? "BLUETOOTH - " +
                    (computerName.isEmpty()
                        ? "SELECT COMPUTER"
                        : computerName)
                : "USB - CHANGE CONNECTION"
        );
    }

    private void saveConnection() {

        getPreferences(MODE_PRIVATE)
            .edit()
            .putBoolean("bluetoothMode", bluetoothMode)
            .putString("computerAddress", computerAddress)
            .putString("computerName", computerName)
            .apply();

        updateConnectionButton();
    }

    private void chooseConnection() {

        if (sending || choosingConnection) return;

        choosingConnection = true;

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Connection method")
            .setItems(
                new String[]{"USB cable", "Bluetooth"},
                (d, index) -> {

                    if (index == 0) {
                        bluetoothMode = false;
                        saveConnection();

                        status.setText("USB selected");
                        status.setTextColor(Color.WHITE);
                    } else {
                        selectBluetoothComputer();
                    }
                }
            )
            .setNegativeButton("Cancel", null)
            .create();

        dialog.setOnDismissListener(d -> {
            choosingConnection = false;
        });

        dialog.show();
    }

    private boolean hasBluetoothPermission() {

        return Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED;
    }

    private BluetoothAdapter bluetoothAdapter() {

        BluetoothManager manager =
            getSystemService(BluetoothManager.class);

        return manager == null
            ? null
            : manager.getAdapter();
    }

    private void selectBluetoothComputer() {

        if (!hasBluetoothPermission()) {

            armed = false;
            nextButton.setEnabled(true);

            requestPermissions(
                new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT
                },
                101
            );

            return;
        }

        BluetoothAdapter adapter = bluetoothAdapter();

        if (adapter == null || !adapter.isEnabled()) {

            status.setText("Enable Bluetooth first.");
            status.setTextColor(RED);
            return;
        }

        ArrayList<BluetoothDevice> devices =
            new ArrayList<>(adapter.getBondedDevices());

        if (devices.isEmpty()) {

            status.setText("Pair your computer in Android settings.");
            status.setTextColor(RED);
            return;
        }

        String[] names = new String[devices.size()];

        for (int i = 0; i < devices.size(); i++) {

            BluetoothDevice device = devices.get(i);

            names[i] = device.getName() +
                " - " + device.getAddress();
        }

        armed = false;
        nextButton.setEnabled(true);

        new AlertDialog.Builder(this)
            .setTitle("Select paired computer")
            .setItems(names, (dialog, index) -> {

                BluetoothDevice device = devices.get(index);

                computerAddress = device.getAddress();
                computerName = device.getName();

                if (computerName == null) {
                    computerName = computerAddress;
                }

                bluetoothMode = true;

                saveConnection();

                status.setText(
                    "Bluetooth selected. Press NEXT SCAN."
                );

                status.setTextColor(TEAL);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private BluetoothDevice selectedBluetoothComputer()
        throws java.io.IOException {

        if (!hasBluetoothPermission()) {
            throw new java.io.IOException(
                "Nearby Devices permission required."
            );
        }

        BluetoothAdapter adapter = bluetoothAdapter();

        if (adapter == null || !adapter.isEnabled()) {
            throw new java.io.IOException(
                "Bluetooth is disabled."
            );
        }

        for (BluetoothDevice device : adapter.getBondedDevices()) {

            if (device.getAddress().equals(computerAddress)) {
                return device;
            }
        }

        throw new java.io.IOException(
            "Select a paired computer."
        );
    }

    private int dp(int value) {
        return Math.round(
            value * getResources().getDisplayMetrics().density
        );
    }

    private TextView createText(
        String text, int size, int color
    ) {
        TextView view = new TextView(this);

        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);

        return view;
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode,
        String[] permissions,
        int[] grantResults
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        );

        if (requestCode == 101) {

            if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                selectBluetoothComputer();

            } else {

                status.setText(
                    "Nearby Devices permission denied."
                );

                status.setTextColor(RED);
            }

            return;
        }

        if (requestCode != 100) return;

        if (requestCode == 100 &&
            grantResults.length > 0 &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {

            startCamera();

        } else {
            status.setText("Camera permission is required.");
            status.setTextColor(RED);
        }
    }

    private void startCamera() {

        ListenableFuture<ProcessCameraProvider> future =
            ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {

            if (destroyed) {
                return;
            }

            try {
                provider = future.get();

                Preview preview = new Preview.Builder().build();

                preview.setSurfaceProvider(
                    previewView.getSurfaceProvider()
                );

                analysis = new ImageAnalysis.Builder()
                    .setBackpressureStrategy(
                        ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                    )
                    .build();

                analysis.setAnalyzer(
                    ContextCompat.getMainExecutor(this),
                    this::analyzeFrame
                );

                provider.unbindAll();

                camera = provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                );

                flashButton.setEnabled(
                    camera.getCameraInfo().hasFlashUnit()
                );

                status.setText("Ready to scan");

            } catch (Exception e) {
                status.setText("Camera error: " + e.getMessage());
                status.setTextColor(RED);
            }

        }, ContextCompat.getMainExecutor(this));
    }

    @androidx.camera.core.ExperimentalGetImage
    private void analyzeFrame(ImageProxy frame) {

        if (destroyed || !armed || sending || choosingConnection ||
            analyzing || frame.getImage() == null) {

            frame.close();
            return;
        }

        analyzing = true;

        try {
            InputImage image = InputImage.fromMediaImage(
                frame.getImage(),
                frame.getImageInfo().getRotationDegrees()
            );

            scanner.process(image)

                .addOnSuccessListener(results -> {

                    if (destroyed || !armed || sending || choosingConnection) {
                        return;
                    }

                    for (Barcode barcode : results) {

                        String value = barcode.getRawValue();

                        if (value == null || value.isEmpty()) {
                            continue;
                        }

                        if (value.length() > 256 ||
                            value.contains("\n") ||
                            value.contains("\r")) {
                            continue;
                        }

                        armed = false;

                        sendIdentifier(value);

                        break;
                    }
                })

                .addOnFailureListener(error -> {
                    if (!destroyed) {
                        status.setText("Recognition error");
                        status.setTextColor(RED);
                    }
                })

                .addOnCompleteListener(task -> {
                    frame.close();
                    analyzing = false;

                    if (destroyed) {
                        scanner.close();
                    }
                });

        } catch (Exception e) {
            frame.close();
            analyzing = false;
        }
    }

    private void sendIdentifier(String identifier) {

        sending = true;

        nextButton.setEnabled(false);
        connectionButton.setEnabled(false);

        final boolean useBluetooth = bluetoothMode;

        status.setText(
            useBluetooth
                ? "Sending via Bluetooth..."
                : "Sending via USB..."
        );

        status.setTextColor(Color.WHITE);

        lastScan.setText(identifier);

        new Thread(() -> {

            boolean success = false;
            String result;

            try {

                if (useBluetooth) {

                    success = bluetoothTransport.send(
                        selectedBluetoothComputer(),
                        identifier
                    );

                } else {

                    success = sendUsb(identifier);
                }

                result = success
                    ? "Received by PC - scan complete"
                    : "PC acknowledgement not received";

            } catch (Exception e) {

                result = "Connection failed: " +
                    (e.getMessage() == null
                        ? e.getClass().getSimpleName()
                        : e.getMessage());
            }

            final boolean delivered = success;
            final String message = result;

            runOnUiThread(() -> {

                if (destroyed) return;

                sending = false;

                status.setText(message);

                status.setTextColor(
                    delivered ? TEAL : RED
                );

                connectionButton.setEnabled(true);
                nextButton.setEnabled(true);
            });

        }).start();
    }

    private boolean sendUsb(String identifier)
        throws java.io.IOException {

        try (Socket socket = new Socket()) {

            socket.connect(
                new InetSocketAddress("127.0.0.1", 8765),
                3000
            );

            socket.setSoTimeout(5000);

            java.io.OutputStream output =
                socket.getOutputStream();

            output.write(
                (identifier + "\n")
                    .getBytes(StandardCharsets.UTF_8)
            );

            output.flush();

            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    socket.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            return "OK".equals(reader.readLine());
        }
    }

    @Override
    protected void onDestroy() {

        destroyed = true;

        bluetoothTransport.close();

        if (analysis != null) {
            analysis.clearAnalyzer();
        }

        if (provider != null) {
            provider.unbindAll();
        }

        if (!analyzing) {
            scanner.close();
        }

        super.onDestroy();
    }
}