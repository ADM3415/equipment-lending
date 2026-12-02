package org.example.equipmentlending.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Item;
import org.example.equipmentlending.model.Staff;
import org.example.equipmentlending.repository.JdbcStaffRepository;
import org.example.equipmentlending.repository.JdbcItemRepository;

public class JdbcItemRepairService {
    private final ConnectionFactory connectionFactory;
    public JdbcItemRepairService(ConnectionFactory connectionFactory){
        if(connectionFactory == null){
            throw new IllegalArgumentException("Connection factory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    
    }
    private void lockItem(Connection connection, int itemId) throws SQLException{
        String sql = """
            SELECT id
            FROM items
            WHERE id = ?
            FOR UPDATE
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql) ) {
            statement.setInt(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("item not found: " + itemId);
                }
            }
        }
    }
    public void markAsRepaired(int itemId, int processedById){
        if(itemId <= 0){
            throw new IllegalArgumentException("Item id must be positive.");
        }
        if(processedById <= 0){
            throw new IllegalArgumentException("Processor's id must be positive.");
        }
        try (Connection connection = connectionFactory.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            JdbcStaffRepository staffRepository = new JdbcStaffRepository(connection);
            JdbcItemRepository itemRepository = new JdbcItemRepository(connection);
            connection.setAutoCommit(false);
            try{
                Staff processedBy = staffRepository.findById(processedById)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Processing staff not found: " + processedById));
                lockItem(connection, itemId);
                Item item = itemRepository.findById(itemId)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Item not found: " + itemId));
                item.markAsRepaired();
                itemRepository.save(item);
                connection.commit();
            }
            catch (SQLException | RuntimeException failure){
                try {
                    connection.rollback();
                } catch (SQLException  rollebackfailure) {
                    failure.addSuppressed(rollebackfailure);
                }
                throw failure;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not mark item as repaired: " + itemId,exception);
        }
    }
}
