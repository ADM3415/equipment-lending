package org.example.equipmentlending.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.model.LoanStatus;
import org.example.equipmentlending.model.Staff;
import org.example.equipmentlending.model.StudentCharge;
import org.example.equipmentlending.model.ChargeType;
import org.example.equipmentlending.model.Item;
import org.example.equipmentlending.model.ItemStatus;
import org.example.equipmentlending.repository.ChargeRepository;
import org.example.equipmentlending.repository.ItemRepository;
import org.example.equipmentlending.repository.LoanRepository;


public class LoanLossService {
    private final LoanRepository loanRepository;
    private final ItemRepository itemRepository;
    private final ChargeRepository chargeRepository;
    public LoanLossService(LoanRepository loanRepository, ItemRepository itemRepository, ChargeRepository chargeRepository){
        if(loanRepository == null){
            throw new IllegalArgumentException("Loan reposatory must not be empty.");
        }
        if(itemRepository == null){
            throw new IllegalArgumentException("Item reposatory must not be empty.");
        }
        if(chargeRepository == null){
            throw new IllegalArgumentException("Charge reposatory must not be empty.");
        }
        this.loanRepository = loanRepository;
        this.itemRepository = itemRepository;
        this.chargeRepository = chargeRepository;
    }
    public Loan reportLoss(int loanId,Staff processedBy,LocalDate lossReportedDate,String description){
        if(loanId <= 0){
            throw new IllegalArgumentException("Loan id must be positive.");
        }
        if(processedBy == null){
            throw new IllegalArgumentException("Processor of the loss must be stated.");
        }
        if(lossReportedDate == null){
            throw new IllegalArgumentException("Loss date must not be empty.");
        }
        if(description == null || description.isBlank()){
            throw new IllegalArgumentException("description must not be empty.");
        }
        Loan loan = loanRepository.findById(loanId)
                                .orElseThrow(() -> new IllegalArgumentException(
                            "Loan not found: " + loanId));
        if(loan.getStatus() != LoanStatus.ACTIVE){
            throw new IllegalStateException("Cannot report a loan if it not active.");
        }
        Item item = loan.getItem();
        if(item.getStatus() != ItemStatus.ON_LOAN){
            throw new IllegalStateException("Cannot mark an item as lost when its not even loaned.");
        }
        loan.markAsLost(processedBy, description, lossReportedDate);
        item.markAsLost();
        long lateDays = Math.max(ChronoUnit.DAYS.between(loan.getDueDate(), lossReportedDate), 0);
        if(lateDays > 0){
            BigDecimal amount = BigDecimal.valueOf(lateDays).multiply(new BigDecimal("5.00"));
            String chargeDescription = "Late loss report: " + lateDays + " day(s) at 5.00 MAD per day.";
            StudentCharge charge = new StudentCharge(loan, ChargeType.LATE_FEE, amount, chargeDescription);
            chargeRepository.save(charge);
        }
        loanRepository.save(loan);
        itemRepository.save(item);
        return loan;
    }
}
