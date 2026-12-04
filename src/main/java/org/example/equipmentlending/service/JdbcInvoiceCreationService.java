package org.example.equipmentlending.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Invoice;
import org.example.equipmentlending.model.StudentCharge;
import org.example.equipmentlending.repository.JdbcChargeRepository;
import org.example.equipmentlending.repository.JdbcInvoiceRepository;
import org.example.equipmentlending.repository.JdbcRowLocks;

public class JdbcInvoiceCreationService {
    private final ConnectionFactory connectionFactory;
    public JdbcInvoiceCreationService(ConnectionFactory connectionFactory){
        if(connectionFactory == null){
            throw new IllegalArgumentException("Connection factory must not be null.");
        }
        this.connectionFactory = connectionFactory;
    }
    public Invoice createInvoice(int chargeId, LocalDate issuedDate){
        if(chargeId <= 0){
            throw new IllegalArgumentException("Charge id must be positive.");
        }
        if(issuedDate == null){
            throw new IllegalArgumentException("An issue date must exist.");
        }
        try (Connection connection = connectionFactory.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            JdbcInvoiceRepository invoiceRepository = new JdbcInvoiceRepository(connection);
            JdbcChargeRepository chargeRepository = new JdbcChargeRepository(connection);
            connection.setAutoCommit(false);
            try{
                JdbcRowLocks locks = new JdbcRowLocks(connection);
                locks.lockCharge(chargeId);
                Optional<Invoice> invoice = invoiceRepository.findByChargeId(chargeId);
                
                if(invoice.isPresent()){
                    connection.commit();
                    return invoice.get();
                }
                StudentCharge charge = chargeRepository.findById(chargeId)
                                                .orElseThrow(() -> new IllegalArgumentException(
                            "Charge not found: " + chargeId));
                Invoice newInvoice = new Invoice(charge, issuedDate);
                invoiceRepository.save(newInvoice);
                connection.commit();
                return newInvoice;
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
            throw new IllegalStateException("Could not make invoice to charge : " + chargeId,exception);
        }
    }
}
