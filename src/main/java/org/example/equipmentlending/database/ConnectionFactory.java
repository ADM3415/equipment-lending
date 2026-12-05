package org.example.equipmentlending.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConnectionFactory {
    private final String url;
    private final String username;
    private final String password;

    public ConnectionFactory() {
        this.url = org.example.equipmentlending.setup.SetupConfig.get("DB_URL");
        this.username = org.example.equipmentlending.setup.SetupConfig.get("DB_USERNAME");
        this.password = org.example.equipmentlending.setup.SetupConfig.get("DB_PASSWORD");

        if (url == null || url.isBlank()) {
            throw new IllegalStateException("DB_URL is not configured.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("DB_USERNAME is not configured.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("DB_PASSWORD is not configured.");
        }
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }
}