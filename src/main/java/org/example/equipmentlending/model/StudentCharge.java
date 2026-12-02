package org.example.equipmentlending.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class StudentCharge {
    private Loan loan;
    private Integer id;
    private ChargeType type;
    private BigDecimal amount;
    private String description;
    private boolean isPaid;
    private final List<Payment> payments = new ArrayList<>();
    public StudentCharge(int id, Loan loan, ChargeType type, BigDecimal amount, String description){
        this(loan, type, amount, description);
        assignId(id);
    }
    public StudentCharge(Loan loan, ChargeType type, BigDecimal amount, String description){
        if(loan == null){
            throw new IllegalArgumentException("Loan must exist.");
        }
        if(type == null){
            throw new IllegalArgumentException("Please precise the charge type.");
        }
        if(description == null || description.isBlank()){
            throw new IllegalArgumentException("Please fill the description slot.");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Charge amount must be positive.");
        }
        if (amount.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new IllegalArgumentException("Charge amount must not exceed 9999999999.99 MAD.");
        }

        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Charge amount must not contain fractions of a centime.");
        }
        this.id = null;
        this.loan = loan; 
        this.type = type;
        this.amount = amount.setScale(2, java.math.RoundingMode.UNNECESSARY);
        this.description = description;
        this.isPaid = false;
    }
    public void assignId(Integer id) {
        if(id == null || id <= 0){
            throw new IllegalArgumentException("Charge ID must be positive.");
        }
        if(this.id != null){
            throw new IllegalStateException("Charge already has an ID.");
        }
        this.id = id;
    }
    public Integer getId(){
        return this.id;
    }
    public boolean isPaid(){
        return this.isPaid;
    }
    public BigDecimal getRemainingAmount() {
        return this.amount.subtract(getTotalPaid());
    }
    public List<Payment> getPayments() {
        return List.copyOf(this.payments);
    }
    public Loan getLoan(){
        return this.loan;
    }
    public ChargeType getChargeType(){
        return this.type;
    }
    public BigDecimal getAmount(){
        return this.amount;
    }
    public String getDescription(){
        return this.description;
    }
    public BigDecimal getTotalPaid(){
        BigDecimal total = BigDecimal.ZERO;
        for( Payment payment : payments){
            total = total.add(payment.getAmount());
        }
        return total;
    }
    public void addPayment(Payment payment) {
        if(payment == null){
            throw new IllegalArgumentException("Payment must not be null.");
        }
        BigDecimal newTotal = getTotalPaid().add(payment.getAmount());
        if(isPaid){
            throw new IllegalStateException("Charge is already fully paid.");
        }
        if(newTotal.compareTo(amount) > 0) {
            throw new IllegalArgumentException("Payment exceeds the remaining amount.");
        }
        if(payments.contains(payment)) {
            throw new IllegalArgumentException("Payment has already been recorded.");
        }
        if (payment.getId() != null) {
            for (Payment existingPayment : payments) {
                if (payment.getId().equals(existingPayment.getId())) {
                    throw new IllegalArgumentException(
                        "Payment has already been recorded."
                    );
                }
            }
        }
        this.payments.add(payment);
        this.isPaid = newTotal.compareTo(amount) == 0;
    }
}