package org.example.equipmentlending;

import org.example.equipmentlending.scanner.ScannerApkInstaller;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class ScannerApkInstallerTest {

    public static void main(String[] args)
        throws Exception {

        String adb = System.getenv("SCANNER_ADB");

        if (adb == null || adb.isBlank()) {
            adb = "adb";
        }

        Process device = new ProcessBuilder(
            adb, "-d", "get-serialno"
        ).redirectErrorStream(true).start();

        if (!device.waitFor(10, TimeUnit.SECONDS)) {

            device.destroyForcibly();

            throw new IllegalStateException(
                "Device detection timed out."
            );
        }

        String serial = new String(
            device.getInputStream().readAllBytes(),
            StandardCharsets.UTF_8
        ).trim();

        if (device.exitValue() != 0) {

            throw new IllegalStateException(serial);
        }

        System.out.println("Device: " + serial);

        ScannerApkInstaller installer =
            new ScannerApkInstaller(adb);

        var result = installer.ensureInstalled(
            serial,
            message -> System.out.println(
                "[INSTALLER] " + message
            )
        );

        System.out.println("RESULT: " + result);

        System.out.println(
            "PASS: Scanner installation check completed"
        );

        var secondCheck = installer.ensureInstalled(
            serial,
            message -> System.out.println(
                "[SECOND CHECK] " + message
            )
        );

        if (secondCheck !=
                ScannerApkInstaller.Result.UP_TO_DATE &&
            secondCheck !=
                ScannerApkInstaller.Result.NEWER_VERSION) {

            throw new AssertionError(
                "Unnecessary installation detected."
            );
        }

        System.out.println(
            "PASS: No unnecessary reinstallation"
        );

        System.out.println(
            "ALL INSTALLER CHECKS PASSED"
        );
    }
}