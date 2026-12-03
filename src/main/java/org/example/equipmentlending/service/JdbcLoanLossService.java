package org.example.equipmentlending.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.model.Staff;
import org.example.equipmentlending.repository.JdbcChargeRepository;
import org.example.equipmentlending.repository.JdbcItemRepository;
import org.example.equipmentlending.repository.JdbcLoanRepository;
import org.example.equipmentlending.repository.JdbcRowLocks;
import org.example.equipmentlending.repository.JdbcStaffRepository;

public class JdbcLoanLossService {
    private final ConnectionFactory connectionFactory;
    public JdbcLoanLossService(ConnectionFactory connectionFactory){
        if(connectionFactory == null){
            throw new IllegalArgumentException("Connection factory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }
    public Loan reportLoss(int loanId, int processedById, LocalDate lossReportedDate, String description){
        if(loanId <= 0){
            throw new IllegalArgumentException("Loan id must be positive.");
        }
        if(processedById <= 0){
            throw new IllegalArgumentException("Processor's id must be positive.");
        }
        if(lossReportedDate == null){
            throw new IllegalArgumentException("Loss date must not be empty.");
        }
        if(description == null || description.isBlank()){
            throw new IllegalArgumentException("description must not be empty.");
        }
        try (Connection connection = connectionFactory.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            JdbcStaffRepository staffRepository = new JdbcStaffRepository(connection);
            JdbcLoanRepository loanRepository = new JdbcLoanRepository(connection);
            JdbcItemRepository itemRepository = new JdbcItemRepository(connection);
            JdbcChargeRepository chargeRepository = new JdbcChargeRepository(connection);
            connection.setAutoCommit(false);
            try{
                JdbcRowLocks locks = new JdbcRowLocks(connection);
                Staff processedBy = staffRepository.findById(processedById)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Processing staff not found: " + processedById));

                Loan loan = loanRepository.findById(loanId)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Loan not found: " + loanId));
                int studentId = loan.getStudent().getId();
                int itemId = loan.getItem().getId();
                locks.lockStudent(studentId);
                locks.lockItem(itemId);
                locks.lockLoan(loanId, studentId, itemId);
                LoanLossService loanLoss = new LoanLossService(loanRepository, itemRepository, chargeRepository);
                Loan lostLoan = loanLoss.reportLoss(loanId, processedBy, lossReportedDate, description);
                connection.commit();
                return lostLoan;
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
            throw new IllegalStateException("Could not report loaned item as lost: " + loanId,exception);
        }
    }
}
