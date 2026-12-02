package org.example.equipmentlending.service;

import java.time.LocalDate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.example.equipmentlending.database.ConnectionFactory;

import org.example.equipmentlending.model.Member;
import org.example.equipmentlending.model.MemberType;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.model.ItemCondition;
import org.example.equipmentlending.model.Staff;

import org.example.equipmentlending.repository.JdbcStudentRepository;
import org.example.equipmentlending.repository.JdbcChargeRepository;
import org.example.equipmentlending.repository.JdbcItemRepository;
import org.example.equipmentlending.repository.JdbcLoanRepository;
import org.example.equipmentlending.repository.JdbcStaffRepository;
import org.example.equipmentlending.repository.JdbcTeacherRepository;


public class JdbcLoanReturnService {
    private final ConnectionFactory connectionFactory;

    public JdbcLoanReturnService(ConnectionFactory connectionFactory) {
        if (connectionFactory == null) {
            throw new IllegalArgumentException("Connection factory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }
    private void lockStudent(Connection connection, int studentId) throws SQLException{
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
    private void lockLoan(Connection connection, int loanId, int expectedStudentId, int expectedItemId) throws SQLException {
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
                    throw new IllegalStateException("Loan references changed. Please retry the return.");
                }
            }
        }
    }
    public Loan returnLoan(int loanId, MemberType returnedByType, int returnedById, int processedById, LocalDate returnDate, ItemCondition returnCondition, String description){
        if(loanId <= 0){
            throw new IllegalArgumentException("Loan id must be positive.");
        }
        if(returnedByType == null){
            throw new IllegalArgumentException("Must provide the member's type.");
        }
        if(returnedById <= 0){
            throw new IllegalArgumentException("Reterner's  id must be positive");
        }
        if(processedById <= 0){
            throw new IllegalArgumentException("Processor's id must be positive");
        }
        if(returnDate == null){
            throw new IllegalArgumentException("Must provide the return date.");
        }
        if(returnCondition == null){
            throw new IllegalArgumentException("Must provide return condition.");
        }
        try (Connection connection = connectionFactory.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            JdbcStudentRepository studentRepository = new JdbcStudentRepository(connection);
            JdbcStaffRepository staffRepository = new JdbcStaffRepository(connection);
            JdbcTeacherRepository teacherRepository = new JdbcTeacherRepository(connection);
            JdbcLoanRepository loanRepository = new JdbcLoanRepository(connection);
            JdbcItemRepository itemRepository = new JdbcItemRepository(connection);
            JdbcChargeRepository chargeRepository = new JdbcChargeRepository(connection);            
            connection.setAutoCommit(false);
            try{
                String sql = """
                    SELECT student_id, item_id
                    FROM loans
                    WHERE id = ?
                """;
                int studentId;
                int itemId;
                try (PreparedStatement statement = connection.prepareStatement(sql) ) {
                    statement.setInt(1, loanId);
                    
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new IllegalArgumentException("Loan not found: " + loanId);
                        }
                        studentId = result.getInt("student_id");
                        itemId = result.getInt("item_id");
                    }
                }
                lockStudent(connection, studentId);
                lockItem(connection, itemId);
                lockLoan(connection, loanId, studentId, itemId);
                Member returnedBy =  switch (returnedByType){
                case STUDENT -> studentRepository.findById(returnedById)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Student not found: " + returnedById));

                case STAFF -> staffRepository.findById(returnedById)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Staff not found: " + returnedById));

                case TEACHER -> teacherRepository.findById(returnedById)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Teacher not found: " + returnedById));
                };
                Staff processedBy = staffRepository.findById(processedById)
                        .orElseThrow(() -> new IllegalArgumentException(
                            "Processing staff not found: " + processedById));
                LoanReturnService loanReturnService = new LoanReturnService(loanRepository, itemRepository, chargeRepository);
                Loan loan = loanReturnService.returnLoan(loanId, returnedBy, processedBy, returnDate, returnCondition, description);
                connection.commit();
                return loan;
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
            throw new IllegalStateException("Could not return loan " + loanId,exception);
        }
    }
}
