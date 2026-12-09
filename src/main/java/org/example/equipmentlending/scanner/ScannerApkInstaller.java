package org.example.equipmentlending.scanner;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.*;

public final class ScannerApkInstaller {

    private final String adbPath;
    private final String packageName;
    private final int versionCode;
    private final String versionName;
    private final int minSdk;

    public ScannerApkInstaller(String adbPath)
        throws IOException {

        this.adbPath = adbPath;

        Properties properties = new Properties();

        try (InputStream input =
            getClass().getResourceAsStream(
                "/scanner/version.properties"
            )) {

            if (input == null) {
                throw new IOException(
                    "Scanner version metadata missing."
                );
            }

            properties.load(input);
        }

        packageName = properties.getProperty("packageName");
        versionCode = Integer.parseInt(
            properties.getProperty("versionCode")
        );
        versionName = properties.getProperty("versionName");
        minSdk = Integer.parseInt(
            properties.getProperty("minSdk")
        );

        if (!"org.example.equipmentlending.scanner"
                .equals(packageName)) {

            throw new IOException(
                "Unexpected scanner package identity."
            );
        }
    }

    public enum Result {
        INSTALLED,
        UPDATED,
        UP_TO_DATE,
        NEWER_VERSION
    }

    public Result ensureInstalled(
        String serial,
        Consumer<String> status
    ) throws Exception {

        status.accept("Checking Android compatibility...");

        int sdk = Integer.parseInt(
            adb(serial, 10,
                "shell", "getprop",
                "ro.build.version.sdk"
            ).trim()
        );

        if (sdk < minSdk) {
            throw new IOException(
                "Android 8.0 or newer is required."
            );
        }

        status.accept("Checking scanner version...");

        int installed = installedVersion(serial);

        if (installed == versionCode) {

            status.accept(
                "Scanner already up to date: " + versionName
            );

            return Result.UP_TO_DATE;
        }

        if (installed > versionCode) {

            status.accept(
                "Keeping newer installed scanner."
            );

            return Result.NEWER_VERSION;
        }

        status.accept(
            installed < 0
                ? "Installing Scanner Companion..."
                : "Updating Scanner Companion..."
        );

        Path apk = Files.createTempFile(
            "equipment-lending-scanner-", ".apk"
        );

        try {

            try (InputStream input =
                getClass().getResourceAsStream(
                    "/scanner/scanner-companion.apk"
                )) {

                if (input == null) {

                    throw new IOException(
                        "Bundled scanner APK missing."
                    );
                }

                Files.copy(
                    input,
                    apk,
                    StandardCopyOption.REPLACE_EXISTING
                );
            }

            String output = adb(
                serial, 120,
                "install", "-r",
                apk.toAbsolutePath().toString()
            );

            if (output.lines().noneMatch(
                line -> line.trim().equals("Success")
            )) {

                throw new IOException(
                    "Scanner installation failed: " + output
                );
            }

            int verified = installedVersion(serial);

            if (verified != versionCode) {

                throw new IOException(
                    "Installed scanner version could not be verified."
                );
            }

            status.accept(
                "Scanner installation verified: " + versionName
            );

            return installed < 0
                ? Result.INSTALLED
                : Result.UPDATED;

        } finally {
            Files.deleteIfExists(apk);
        }
    }

    private int installedVersion(String serial)
        throws Exception {

        String packages = adb(
            serial, 15,
            "shell", "pm", "list", "packages", packageName
        );

        boolean installed = packages.lines().anyMatch(
            line -> line.trim().equals(
                "package:" + packageName
            )
        );

        if (!installed) {
            return -1;
        }

        String information = adb(
            serial, 15,
            "shell", "dumpsys", "package", packageName
        );

        Matcher matcher = Pattern.compile(
            "\\bversionCode=(\\d+)"
        ).matcher(information);

        if (!matcher.find()) {

            throw new IOException(
                "Unable to determine installed scanner version."
            );
        }

        return Integer.parseInt(matcher.group(1));
    }

    private String adb(
        String serial,
        int timeout,
        String... args
    ) throws Exception {

        List<String> command = new ArrayList<>();

        command.add(adbPath);
        command.add("-s");
        command.add(serial);
        command.addAll(Arrays.asList(args));

        Path log = Files.createTempFile(
            "equipment-scanner-adb-", ".log"
        );

        Process process = null;

        try {

            process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();

            if (!process.waitFor(
                timeout, TimeUnit.SECONDS
            )) {

                throw new IOException(
                    "ADB operation timed out."
                );
            }

            String output = Files.readString(
                log, StandardCharsets.UTF_8
            ).trim();

            if (process.exitValue() != 0) {
                throw new IOException(output);
            }

            return output;

        } finally {

            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }

            Files.deleteIfExists(log);
        }
    }
}