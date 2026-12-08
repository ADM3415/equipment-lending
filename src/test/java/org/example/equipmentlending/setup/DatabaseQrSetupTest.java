package org.example.equipmentlending.setup;

import java.sql.*;
import java.util.Properties;

public class DatabaseQrSetupTest {

    public static void main(String[] args) throws Exception {

        String db = "el_qr_fresh_" + System.currentTimeMillis();

        String password = System.getenv("DB_PASSWORD");

        if (password == null) {
            throw new IllegalStateException(
                "Set DB_PASSWORD before running this test."
            );
        }

        System.out.println("Test database: " + db);

        Properties config = DatabaseSetup.initialize(
            "localhost", 3306, db, "root", password
        );

        System.out.println("PASS: Fresh database initialized");
        System.out.println("Test account: " +
            config.getProperty("DB_USERNAME"));

        try (Connection c = DriverManager.getConnection(
                config.getProperty("DB_URL"),
                config.getProperty("DB_USERNAME"),
                config.getProperty("DB_PASSWORD"));
             Statement s = c.createStatement()) {

            c.setAutoCommit(false);

            try {
                s.executeUpdate("""
                    INSERT INTO items
                    (id,name,type,item_condition,
                    storage_location,status)
                    VALUES
                    (1,'QR Test Laptop','LAPTOP',
                    'GOOD','TEST','IN_STOCK')
                    """);

                String token;

                try (ResultSet r = s.executeQuery(
                        "SELECT qr_token FROM items WHERE id=1")) {

                    require(r.next(), "Equipment exists");

                    token = r.getString(1);

                    require(token != null &&
                        token.length() == 36,
                        "Automatic QR token generation");
                }

                try (ResultSet r = s.executeQuery(
                    "SELECT COUNT(*) FROM equipment_qr_registry")) {

                    require(r.next() && r.getInt(1) == 1,
                        "Automatic QR registry insertion");
                }

                s.executeUpdate("""
                    UPDATE items
                    SET name='Updated Laptop'
                    WHERE id=1
                    """);

                try (ResultSet r = s.executeQuery(
                        "SELECT qr_token FROM items WHERE id=1")) {

                    require(r.next() &&
                        token.equals(r.getString(1)),
                        "Token preserved during update");
                }

                expectError(s,
                    "UPDATE items SET qr_token=UUID() WHERE id=1",
                    1644,
                    "QR identity immutability");

                expectError(s,
                    "DELETE FROM equipment_qr_registry",
                    1142,
                    "Direct registry deletion prohibited");

                expectError(s,
                    "UPDATE equipment_qr_registry SET qr_token=UUID()",
                    1142,
                    "Direct registry modification prohibited");

                expectError(s,
                    "INSERT INTO equipment_qr_registry(qr_token) VALUES(UUID())",
                    1142,
                    "Direct registry insertion prohibited");

            } finally {
                c.rollback();
            }
        }

        System.out.println("ALL FRESH DATABASE TESTS PASSED");
        System.out.println("Disposable database: " + db);
    }

    private static void require(
        boolean condition, String description
    ) {
        if (!condition) {
            throw new AssertionError("FAIL: " + description);
        }

        System.out.println("PASS: " + description);
    }

    private static void expectError(
        Statement s, String sql, int code,
        String description
    ) throws SQLException {

        try {
            s.executeUpdate(sql);
        } catch (SQLException e) {
            if (e.getErrorCode() == code) {
                System.out.println("PASS: " + description);
                return;
            }

            throw e;
        }

        throw new AssertionError("FAIL: " + description);
    }
}