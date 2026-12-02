package org.example.equipmentlending.service;

import java.time.LocalDate;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;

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
        throw new UnsupportedOperationException("Not implemented yet.");
    }
}
