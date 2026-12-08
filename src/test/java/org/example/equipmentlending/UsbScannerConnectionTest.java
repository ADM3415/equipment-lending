package org.example.equipmentlending;

import org.example.equipmentlending.scanner.UsbConnectionManager;

public class UsbScannerConnectionTest {

    public static void main(String[] args)
        throws Exception {

        String adb = System.getenv("SCANNER_ADB");

        if (adb == null || adb.isBlank()) {
            adb = "adb";
        }

        UsbConnectionManager manager =
            new UsbConnectionManager(
                adb,
                status -> System.out.println(
                    "[STATUS] " + status
                ),
                scan -> System.out.println(
                    "[SCAN] " + scan
                )
            );

        try {
            manager.start();

            System.out.println(
                "Press ENTER to stop the scanner receiver."
            );

            System.in.read();

        } finally {
            manager.close();
        }

        System.out.println("Scanner receiver stopped.");
    }
}