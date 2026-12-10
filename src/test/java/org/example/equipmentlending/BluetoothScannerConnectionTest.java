package org.example.equipmentlending;

import org.example.equipmentlending.scanner
    .BluetoothConnectionManager;

import java.util.concurrent.atomic.AtomicInteger;

public class BluetoothScannerConnectionTest {

    public static void main(String[] args)
        throws Exception {

        String port = args.length > 0
            ? args[0]
            : "COM11";

        AtomicInteger count = new AtomicInteger();

        try (BluetoothConnectionManager manager =
            new BluetoothConnectionManager(
                port,
                status -> System.out.println(
                    "[STATUS] " + status
                ),
                value -> System.out.println(
                    "[SCAN " +
                    count.incrementAndGet() +
                    "] " + value
                )
            )) {

            manager.start();

            System.out.println(
                "Scan QR codes using Bluetooth."
            );

            System.out.println(
                "Press Enter to stop the test."
            );

            System.in.read();
        }

        System.out.println(
            "Total scans received: " + count.get()
        );
    }
}