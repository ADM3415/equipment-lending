package org.example.equipmentlending;

import org.example.equipmentlending.service.EquipmentQrService;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

public class EquipmentQrServiceTest {

    public static void main(String[] args) throws Exception {

        String token =
            "550e8400-e29b-41d4-a716-446655440000";

        String expected = "EL:1:" + token;

        require(
            EquipmentQrService.payload(token).equals(expected),
            "Correct QR payload"
        );

        require(
            EquipmentQrService.extractToken(expected).equals(token),
            "Correct token extraction"
        );

        require(
            EquipmentQrService.displayId(42).equals("EQ-000042"),
            "Professional equipment ID formatting"
        );

        BufferedImage image =
            EquipmentQrService.generate(token, 512);

        require(
            image.getWidth() == 512 &&
            image.getHeight() == 512,
            "QR image dimensions"
        );

        String decoded = decode(image);

        require(
            decoded.equals(expected),
            "Generated QR code decodes correctly"
        );

        BufferedImage secondImage =
            EquipmentQrService.generate(token, 256);

        require(
            decode(secondImage).equals(expected),
            "Reprinting preserves QR identity"
        );

        reject(
            () -> EquipmentQrService.payload("invalid"),
            "Invalid token rejected"
        );

        reject(
            () -> EquipmentQrService.extractToken("123456789"),
            "Unrelated barcode rejected"
        );

        reject(
            () -> EquipmentQrService.extractToken(
                "EL:2:" + token
            ),
            "Unsupported QR version rejected"
        );

        Path output = Path.of(
            "target", "equipment-qr-test.png"
        );

        Files.createDirectories(output.getParent());

        EquipmentQrService.savePng(token, 512, output);

        require(
            Files.size(output) > 0 &&
            decode(ImageIO.read(output.toFile())).equals(expected),
            "PNG export and decoding"
        );

        System.out.println(
            "ALL QR GENERATION TESTS PASSED"
        );

        System.out.println(
            "Test image: " + output.toAbsolutePath()
        );
    }

    private static String decode(
        BufferedImage image
    ) throws Exception {

        BinaryBitmap bitmap = new BinaryBitmap(
            new HybridBinarizer(
                new BufferedImageLuminanceSource(image)
            )
        );

        return new MultiFormatReader()
            .decode(bitmap)
            .getText();
    }

    private static void require(
        boolean condition, String description
    ) {
        if (!condition) {
            throw new AssertionError("FAIL: " + description);
        }

        System.out.println("PASS: " + description);
    }

    private static void reject(
        Runnable operation, String description
    ) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            System.out.println("PASS: " + description);
            return;
        }

        throw new AssertionError("FAIL: " + description);
    }
}