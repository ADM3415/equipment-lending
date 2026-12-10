package org.example.equipmentlending.repository;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.service.EquipmentQrService;

import java.sql.*;
import java.util.Optional;

public final class EquipmentQrRepository {

    public record EquipmentLabel(
        int id,
        String name,
        String type,
        String location,
        String token
    ) {
        public String displayId() {
            return EquipmentQrService.displayId(id);
        }
    }

    public Optional<EquipmentLabel> findById(int id)
        throws SQLException {

        if (id <= 0) {
            throw new IllegalArgumentException("Invalid equipment ID.");
        }

        return find("id", id);
    }

    public Optional<EquipmentLabel> findByPayload(String payload)
        throws SQLException {

        String token = EquipmentQrService.extractToken(payload);

        return find("qr_token", token);
    }

    public java.util.List<EquipmentLabel> listLabels() throws SQLException {
        var result = new java.util.ArrayList<EquipmentLabel>();
        try (Connection c = new ConnectionFactory().openConnection();
             PreparedStatement p = c.prepareStatement(
                 "SELECT id, name, type, storage_location, qr_token FROM items ORDER BY id");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) result.add(new EquipmentLabel(rs.getInt("id"),
                rs.getString("name"), rs.getString("type"),
                rs.getString("storage_location"), rs.getString("qr_token")));
        }
        return java.util.List.copyOf(result);
    }

    private Optional<EquipmentLabel> find(
        String column, Object value
    ) throws SQLException {

        String sql =
            "SELECT id, name, type, storage_location, qr_token " +
            "FROM items WHERE " + column + " = ?";

        try (
            Connection c = new ConnectionFactory().openConnection();
            PreparedStatement p = c.prepareStatement(sql)
        ) {
            p.setObject(1, value);

            try (ResultSet r = p.executeQuery()) {

                if (!r.next()) {
                    return Optional.empty();
                }

                return Optional.of(new EquipmentLabel(
                    r.getInt("id"),
                    r.getString("name"),
                    r.getString("type"),
                    r.getString("storage_location"),
                    r.getString("qr_token")
                ));
            }
        }
    }
}