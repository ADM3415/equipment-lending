package org.example.equipmentlending.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;


public class JdbcRowLocks {
    private final Connection connection;
    public JdbcRowLocks(Connection connection){
        if(connection == null){
            throw new IllegalArgumentException("Connection must not be null.");
        }
        this.connection = connection;
    }
    public void lockStudent(int studentId) throws SQLException{
        String sql = """
            SELECT id
            FROM students
            WHERE id = ?
            FOR UPDATE
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql) ) {
            statement.setInt(1, studentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Student not found: " + studentId);
                }
            }
        }
    }
    public void lockItem(int itemId) throws SQLException{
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
    public void lockLoan(int loanId, int expectedStudentId, int expectedItemId) throws SQLException {
        String sql = """
            SELECT student_id, item_id
            FROM loans
            WHERE id = ?
            FOR UPDATE
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql) ) {
            statement.setInt(1, loanId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Loan not found: " + loanId);
                }
                if(result.getInt("student_id") != expectedStudentId || result.getInt("item_id") != expectedItemId){
                    throw new IllegalStateException("Loan references changed. Please retry the operation.");
                }
            }
        }
    }
    public  void lockCharge(int chargeId) throws SQLException{
        String sql = """
            SELECT id
            FROM student_charges
            WHERE id = ?
            FOR UPDATE
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql) ) {
            statement.setInt(1, chargeId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Charge not found: " + chargeId);
                }
            }
        }
    }
}
