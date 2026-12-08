package org.example.equipmentlending.scanner;

import android.Manifest;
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

        if (destroyed || !armed || sending ||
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

                    if (destroyed || !armed || sending) {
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

        status.setText("Sending to computer...");
        status.setTextColor(Color.WHITE);

        lastScan.setText(identifier);

        new Thread(() -> {

            boolean success = false;
            String result;

            try (Socket socket = new Socket()) {

                socket.connect(
                    new InetSocketAddress("127.0.0.1", 8765),
                    3000
                );

                socket.setSoTimeout(5000);

                PrintWriter writer = new PrintWriter(
                    new java.io.OutputStreamWriter(
                        socket.getOutputStream(),
                        StandardCharsets.UTF_8
                    ),
                    true
                );

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        socket.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                );

                writer.println(identifier);

                String response = reader.readLine();

                success = "OK".equals(response);

                result = success
                    ? "Received by PC - scan complete"
                    : "PC acknowledgement not received";

            } catch (Exception e) {
                result = "Connection failed";
            }

            final boolean delivered = success;
            final String message = result;

            runOnUiThread(() -> {

                if (destroyed) {
                    return;
                }

                sending = false;

                status.setText(message);

                status.setTextColor(
                    delivered ? TEAL : RED
                );

                nextButton.setEnabled(true);
            });

        }).start();
    }

    @Override
    protected void onDestroy() {

        destroyed = true;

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