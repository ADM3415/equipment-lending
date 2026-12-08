package org.example.equipmentlending.setup;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Per-user Windows configuration. Existing environment variables take precedence. */
public final class SetupConfig {
    private static final Set<String> SECRET = Set.of("DB_PASSWORD", "SMTP_PASSWORD");
    private static final String[] KEYS = {"DB_URL","DB_USERNAME","DB_PASSWORD","SMTP_USERNAME","SMTP_PASSWORD"};
    private static volatile Properties cached;
    private SetupConfig() {}
    private static Path file() {
        String local = System.getenv("LOCALAPPDATA");
        return Path.of(local == null ? System.getProperty("user.home") : local, "EquipmentLending", "settings.properties");
    }
    public static String get(String key) {
        String[] group = key.startsWith("DB_") ? new String[]{"DB_URL","DB_USERNAME","DB_PASSWORD"} : new String[]{"SMTP_USERNAME","SMTP_PASSWORD"};
        if (Arrays.stream(group).anyMatch(k -> System.getenv(k) != null && !System.getenv(k).isBlank())) return System.getenv(key);
        return saved().getProperty(key);
    }
    private static synchronized Properties saved() {
        if (cached != null) return cached;
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (InputStream in = Files.newInputStream(file())) {
                p.load(in);
                for (String key : SECRET) if (p.containsKey(key)) p.setProperty(key, crypt(p.getProperty(key), false));
            } catch (Exception e) { throw new IllegalStateException("Cannot read saved setup settings. Run with --setup to reconfigure.", e); }
        }
        return cached = p;
    }
    public static boolean configured() {
        try { return Arrays.stream(KEYS).limit(3).allMatch(k -> get(k) != null && !get(k).isBlank()); }
        catch (IllegalStateException e) { return false; }
    }
    public static synchronized void save(Properties values) throws Exception {
        Properties p = new Properties();
        for (String k : KEYS) {
            String v = values.getProperty(k);
            if (v != null && !v.isBlank()) p.setProperty(k, SECRET.contains(k) ? crypt(v,true) : v);
        }
        Path dest = file(); Files.createDirectories(dest.getParent());
        Path tmp = Files.createTempFile(dest.getParent(), "settings-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(tmp)) { p.store(out, "Equipment Lending - passwords protected by Windows DPAPI"); }
            Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(tmp); }
        cached = new Properties(); cached.putAll(values);
    }
    /** Read only persisted values, never environment overrides. */
    public static synchronized String savedValue(String key) {
        return saved().getProperty(key);
    }
    public static boolean emailOverridden() {
        return java.util.stream.Stream.of("SMTP_USERNAME", "SMTP_PASSWORD")
            .anyMatch(k -> System.getenv(k) != null && !System.getenv(k).isBlank());
    }
    public static synchronized void saveEmail(String address, String password) throws Exception {
        if (emailOverridden()) throw new IllegalStateException("Email settings are overridden by environment variables.");
        Properties values = new Properties();
        values.putAll(saved());
        values.setProperty("SMTP_USERNAME", address);
        values.setProperty("SMTP_PASSWORD", password);
        save(values);
    }
    // DPAPI CurrentUser: credentials are passed through stdin, not command-line arguments.
    private static String crypt(String value, boolean encrypt) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new IOException("Persistent setup requires Windows DPAPI.");
        String operation = encrypt ? "Protect" : "Unprotect";
        String command = "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; " +
            "$b=[Convert]::FromBase64String([Console]::ReadLine()); " +
            "$r=[System.Security.Cryptography.ProtectedData]::" + operation + "($b,$null,[System.Security.Cryptography.DataProtectionScope]::CurrentUser); " +
            "[Console]::WriteLine([Convert]::ToBase64String($r))";
        String windows = System.getenv("SystemRoot");
        if (windows == null) throw new IOException("Windows system directory is unavailable.");
        Process p = new ProcessBuilder(Path.of(windows,"System32","WindowsPowerShell","v1.0","powershell.exe").toString(),"-NoProfile","-NonInteractive","-Command",command).redirectErrorStream(true).start();
        try {
            try (Writer out = new OutputStreamWriter(p.getOutputStream(),StandardCharsets.US_ASCII)) {
                out.write(encrypt ? Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)) : value); out.write("\n");
            }
            if (!p.waitFor(20,TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IOException("Windows credential protection timed out."); }
            String result = new String(p.getInputStream().readAllBytes(),StandardCharsets.US_ASCII).trim();
            if (p.exitValue()!=0) throw new IOException("Windows credential protection failed.");
            return encrypt ? Base64.getEncoder().encodeToString(Base64.getDecoder().decode(result)) : new String(Base64.getDecoder().decode(result),StandardCharsets.UTF_8);
        } finally { if (p.isAlive()) p.destroyForcibly(); }
    }
}
