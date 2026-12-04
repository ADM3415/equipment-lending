package org.example.equipmentlending.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

import org.example.equipmentlending.database.ConnectionFactory;

import org.example.equipmentlending.model.Payment;
import org.example.equipmentlending.model.Staff;
import org.example.equipmentlending.model.StudentCharge;

import org.example.equipmentlending.repository.JdbcChargeRepository;
import org.example.equipmentlending.repository.JdbcRowLocks;
import org.example.equipmentlending.repository.JdbcStaffRepository;

public class JdbcPaymentService {
    private final ConnectionFactory connectionFactory;
    public JdbcPaymentService(ConnectionFactory connectionFactory){
        if(connectionFactory == null){
            throw new IllegalArgumentException("Connection factory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }
    public Payment recordPayment(int chargeId, BigDecimal amount, LocalDate paymentDate, String receiptReference, int processedById){
        if(chargeId <=0){
            throw new IllegalArgumentException("Charge id must be positive.");
        }
        if(amount == null || amount.compareTo(BigDecimal.ZERO) <= 0){
            throw new IllegalArgumentException("Amount must be positive.");
        }
        if(paymentDate == null){
            throw new IllegalArgumentException("Payment date cannot be null.");
        }
        if(receiptReference == null || receiptReference.isBlank()){
            throw new IllegalArgumentException("Reciept reference must be provided.");
        }
        if(processedById <=0){
            throw new IllegalArgumentException("Processor's id must be positive.");
        }
        try (Connection connection = connectionFactory.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            JdbcStaffRepository staffRepository = new JdbcStaffRepository(connection);
            JdbcChargeRepository chargeRepository = new JdbcChargeRepository(connection);
            connection.setAutoCommit(false);
            try{
                Staff processedBy = staffRepository.findById(processedById)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Processing staff not found: " + processedById));
                JdbcRowLocks locks = new JdbcRowLocks(connection);
                locks.lockCharge(chargeId);
                StudentCharge charge = chargeRepository.findById(chargeId)
                                    .orElseThrow(() -> new IllegalArgumentException(
                            "Charge not found: " + chargeId));
                Payment payment = new Payment(amount, paymentDate, receiptReference, processedBy);
                charge.addPayment(payment);
                chargeRepository.save(charge);
                connection.commit();
                return payment;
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
            throw new IllegalStateException("Could not make payment to charge : " + chargeId,exception);
        }
    }
}
