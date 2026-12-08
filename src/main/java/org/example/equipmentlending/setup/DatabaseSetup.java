package org.example.equipmentlending.setup;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.regex.*;

final class DatabaseSetup {
    private static final List<String> TABLES = List.of("members","items","students","staff","teachers","loans","student_charges","payments","invoices","equipment_qr_registry");
    static String url(String host, int port, String db) {
        if (!host.matches("[A-Za-z0-9.-]+") || port < 1 || port > 65535 || !db.matches("[A-Za-z0-9_]{1,64}")) throw new IllegalArgumentException("Invalid hostname, port or database name.");
        return "jdbc:mysql://"+host+":"+port+"/"+db+"?sslMode="+(host.equalsIgnoreCase("localhost")||host.equals("127.0.0.1")?"REQUIRED":"VERIFY_IDENTITY")+"&connectTimeout=5000&socketTimeout=15000";
    }
    private static Map<String,String> definitions() throws IOException {
        try (InputStream in=DatabaseSetup.class.getResourceAsStream("/setup/schema.sql")) {
            if(in==null) throw new IOException("Bundled database/schema.sql is missing.");
            String dump=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            Matcher m=Pattern.compile("(?ms)^CREATE TABLE `([a-z_]+)` \\(.*?^\\) ENGINE=InnoDB[^;]*;").matcher(dump);
            Map<String,String> result=new HashMap<>();
            while(m.find()) { if(result.put(m.group(1),m.group())!=null) throw new IOException("Duplicate table definition."); }
            if(!result.keySet().equals(Set.copyOf(TABLES))) throw new IOException("Schema does not match the expected ten tables.");
            return result;
        }
    }
    static void verify(String url,String user,String password) throws Exception {
        Map<String,String> defs=definitions();
        try(Connection c=DriverManager.getConnection(url,user,password); Statement s=c.createStatement()) {
            try (ResultSet column = s.executeQuery("SHOW COLUMNS FROM `loans` LIKE 'id'")) {
                if (!column.next() || !column.getString("Extra").toLowerCase(Locale.ROOT).contains("auto_increment")) {
                    throw new SQLException("This database needs the 003_auto_loan_ids.sql migration before use.", "EL001");
                }
            }
            for(String table:TABLES) {
                Matcher m=Pattern.compile("(?m)^\\s+`([a-z_]+)`\\s+").matcher(defs.get(table));
                List<String> cols=new ArrayList<>(); while(m.find()) cols.add("`"+m.group(1)+"`");
                if(cols.isEmpty()) throw new IOException("Missing table columns.");
                try(ResultSet ignored=s.executeQuery("SELECT "+String.join(",",cols)+" FROM `"+table+"` LIMIT 0")) {}
            }
        }
    }
    static Properties initialize(String host,int port,String db,String admin,String password) throws Exception {
        if (!host.equalsIgnoreCase("localhost") && !host.equals("127.0.0.1")) throw new IllegalArgumentException("Automatic database creation is local only. For a remote server, ask its administrator to provision the schema and account.");
        String user = "el_" + UUID.randomUUID().toString().replace("-", "").substring(0,16);
        String secret = "Aa9!" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        Map<String,String> defs=definitions();
        String dbUrl=url(host,port,db);
        String serverUrl=dbUrl.replace("/"+db+"?","/?");
        try(Connection c=DriverManager.getConnection(serverUrl,admin,password);Statement s=c.createStatement()) {
            // Never modify an existing database, even if it appears empty.
            s.executeUpdate("CREATE DATABASE `"+db+"` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            s.execute("USE `"+db+"`");
            for(String table:TABLES) s.executeUpdate(defs.get(table));

            s.executeUpdate("""
                CREATE TRIGGER items_prevent_qr_token_change
                BEFORE UPDATE ON items
                FOR EACH ROW
                BEGIN
                    IF NOT (NEW.qr_token <=> OLD.qr_token) THEN
                        SIGNAL SQLSTATE '45000'
                        SET MESSAGE_TEXT =
                            'Equipment QR identity cannot be changed.';
                    END IF;
                END
                """);

            s.executeUpdate("""
                CREATE TRIGGER items_register_qr_identity
                AFTER INSERT ON items
                FOR EACH ROW
                BEGIN
                    INSERT INTO equipment_qr_registry (qr_token)
                    VALUES (NEW.qr_token);
                END
                """);
            s.executeUpdate("CREATE USER '"+user+"'@'localhost' IDENTIFIED BY '"+secret+"'");
            for (String table : TABLES) {
                String privileges = table.equals("equipment_qr_registry")
                    ? "SELECT"
                    : "SELECT, INSERT, UPDATE, DELETE";

                s.executeUpdate(
                    "GRANT " + privileges +
                    " ON `" + db + "`.`" + table +
                    "` TO '" + user + "'@'localhost'"
                );
            }
        }
        verify(dbUrl,user,secret);
        Properties p = new Properties(); p.setProperty("DB_URL",dbUrl); p.setProperty("DB_USERNAME",user); p.setProperty("DB_PASSWORD",secret); return p;
    }
}
