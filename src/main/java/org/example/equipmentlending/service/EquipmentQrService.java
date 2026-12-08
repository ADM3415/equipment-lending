package org.example.equipmentlending.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.client.j2se.MatrixToImageWriter;

import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;

public final class EquipmentQrService {

    private static final String PREFIX = "EL:1:";

    private EquipmentQrService() {
    }

    public static String payload(String token) {

        if (token == null || !token.matches(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-" +
            "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-" +
            "[0-9a-fA-F]{12}"
        )) {
            throw new IllegalArgumentException(
                "Invalid equipment QR identity."
            );
        }

        return PREFIX + UUID.fromString(token).toString();
    }

    public static String extractToken(String value) {

        if (value == null || !value.startsWith(PREFIX)) {
            throw new IllegalArgumentException(
                "Not an Equipment Lending QR code."
            );
        }

        return payload(
            value.substring(PREFIX.length())
        ).substring(PREFIX.length());
    }

    public static String displayId(int id) {

        if (id <= 0) {
            throw new IllegalArgumentException(
                "Equipment ID must be positive."
            );
        }

        return String.format(Locale.ROOT, "EQ-%06d", id);
    }

    public static BufferedImage generate(
        String token, int size
    ) throws WriterException {

        if (size < 128 || size > 4096) {
            throw new IllegalArgumentException(
                "QR image size must be between 128 and 4096."
            );
        }

        Map<EncodeHintType, Object> hints = Map.of(
            EncodeHintType.ERROR_CORRECTION,
            ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN, 4,
            EncodeHintType.CHARACTER_SET, "UTF-8"
        );

        BitMatrix matrix = new QRCodeWriter().encode(
            payload(token),
            BarcodeFormat.QR_CODE,
            size,
            size,
            hints
        );

        return MatrixToImageWriter.toBufferedImage(matrix);
    }

    public static void savePng(
        String token, int size, Path destination
    ) throws WriterException, IOException {

        boolean written = ImageIO.write(
            generate(token, size),
            "PNG",
            destination.toFile()
        );

        if (!written) {
            throw new IOException("Unable to write QR image.");
        }
    }
}