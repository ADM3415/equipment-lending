package org.example.equipmentlending.setup;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

/** Installs the official server package through WinGet; never reconfigures a server silently. */
final class MySqlPrerequisite {
    private static final String PACKAGE = "Oracle.MySQL";
    private MySqlPrerequisite() {}
    static boolean listening(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 1000);
            return true;
        } catch (IOException e) { return false; }
    }
    static Optional<Path> configurator() {
        String programFiles = System.getenv("ProgramFiles");
        if (programFiles == null) return Optional.empty();
        Path bin = Path.of(programFiles,"MySQL","MySQL Server 8.4","bin");
        for (String name : List.of("mysql-configurator.exe","mysql_configurator.exe")) {
            Path candidate = bin.resolve(name);
            if (Files.isRegularFile(candidate)) return Optional.of(candidate);
        }
        return Optional.empty();
    }
    static boolean standardInstallPresent() {
        String pf = System.getenv("ProgramFiles");
        if (pf == null) return false;
        Path root = Path.of(pf,"MySQL");
        if (!Files.isDirectory(root)) return false;
        try (var children = Files.list(root)) {
            return children.anyMatch(p -> Files.isRegularFile(p.resolve("bin").resolve("mysqld.exe")));
        } catch (IOException e) { return false; }
    }
    static String latest84(String output) throws IOException {
        Matcher matcher = Pattern.compile("(?m)^\\s*(8\\.4\\.(\\d+))\\s*$").matcher(output);
        int max = -1; String version = null;
        while (matcher.find()) {
            int patch = Integer.parseInt(matcher.group(2));
            if (patch > max) { max = patch; version = matcher.group(1); }
        }
        if (version == null) throw new IOException("WinGet did not list a MySQL 8.4 release. Use the official MySQL download instead.");
        return version;
    }
    static String install() throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new IOException("MySQL installation is available only on Windows.");
        if (listening(3306) || standardInstallPresent()) return "A local database listener or MySQL installation already exists. No installation was attempted. Use its configuration, or start its service.";
        // Use the Windows App Installer alias, not a binary in the working directory.
        String local = System.getenv("LOCALAPPDATA");
        if (local == null) throw new IOException("Windows local app directory is unavailable.");
        Path winget = Path.of(local,"Microsoft","WindowsApps","winget.exe");
        if (!Files.exists(winget)) throw new IOException("WinGet is unavailable. Install Microsoft App Installer or use the official MySQL download.");
        Result installed = run(winget,List.of("list","--id",PACKAGE,"--exact","--source","winget","--accept-source-agreements","--disable-interactivity"),120);
        if (installed.code == 0) return "WinGet reports MySQL is already installed. No installation was attempted. Use its existing configuration.";
        // Only proceed for WinGet's documented no-applications-found result, not other errors.
        if (installed.code != (int)0x8A150014L) throw new IOException("Could not verify whether MySQL is already installed (WinGet exit " + installed.code + "). Use the official installer if appropriate.");
        Result versions = run(winget,List.of("show","--id",PACKAGE,"--exact","--source","winget","--versions","--accept-source-agreements","--disable-interactivity"),120);
        if (versions.code != 0) throw new IOException("WinGet could not retrieve MySQL versions (exit " + versions.code + ").");
        String version = latest84(versions.output);
        Result result = run(winget,List.of("install","--id",PACKAGE,"--exact","--version",version,"--source","winget","--interactive","--no-upgrade","--accept-source-agreements","--disable-interactivity"),0);
        if (result.code != 0) throw new IOException("MySQL installation did not complete (WinGet exit " + result.code + "). Check the installer or use the official download.");
        return "MySQL installation completed. If MySQL Configurator is not open, use the Open MySQL Configurator button. Configure a local Windows service, port 3306, and your own root password. Return here when the server is running.";
    }
    private record Result(int code,String output) {}
    private static Result run(Path exe,List<String> args,int seconds) throws Exception {
        var command = new ArrayList<String>(); command.add(exe.toString()); command.addAll(args);
        Path log = Files.createTempFile("equipment-mysql-", ".log");
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            if (seconds > 0 && !p.waitFor(seconds,TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IOException("WinGet query timed out."); }
            if (seconds == 0) p.waitFor(); // Interactive MSI/UAC needs user time; do not forcibly interrupt installation.
            return new Result(p.exitValue(),Files.readString(log,StandardCharsets.UTF_8));
        } finally { Files.deleteIfExists(log); }
    }
}
