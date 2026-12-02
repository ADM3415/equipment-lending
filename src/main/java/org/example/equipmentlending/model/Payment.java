package org.example.equipmentlending.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Payment {
    private final BigDecimal amount;
    private final LocalDate paymentDate;
    private final String receiptReference;
    private final Staff staff;
    private Integer id;
    public Payment(BigDecimal amount, LocalDate paymentDate, String receiptReference, Staff staff){
        if(amount == null || amount.signum() <= 0 ){
            throw new IllegalArgumentException("Amount paid must be positive.");
        }
        if(paymentDate == null){
            throw new IllegalArgumentException("Payment date must be provided.");
        }
        if(receiptReference == null || receiptReference.isBlank()){
            throw new IllegalArgumentException("Please provide the receipt reference.");
        }
        if(staff == null){
            throw new IllegalArgumentException("Staff must process the paiment.");
        }
        if(amount.compareTo(new BigDecimal("9999999999.99")) > 0){
            throw new IllegalArgumentException("Payment amount must not exceed 9999999999.99 MAD.");
        }

        if(amount.stripTrailingZeros().scale() > 2){
            throw new IllegalArgumentException("Payment amount must not contain fractions of a centime.");
        }
        this.amount = amount.setScale(2, java.math.RoundingMode.UNNECESSARY);
        this.paymentDate = paymentDate;
        this.receiptReference = receiptReference;
        this.staff = staff;
    }
    public Payment(BigDecimal amount, LocalDate paymentDate, String receiptReference, Staff staff, Integer id){
        if(id == null || id <= 0){
            throw new IllegalArgumentException("Payment id must be positive.");
        }
        this(amount, paymentDate, receiptReference, staff);
        this.id = id;
    }
    public void assignId(Integer id){
        if(id == null || id <= 0){
            throw new IllegalArgumentException("Payment id must be positive.");
        }
        if(this.id != null){
            throw new IllegalStateException("Payment already has an id.");
        }
        this.id = id;
    }
    public Integer getId(){
        return this.id;
    }
    public BigDecimal getAmount(){
        return this.amount;
    }
    public LocalDate getPaymentDate(){
        return this.paymentDate;
    }
    public String getReceiptReference(){
        return this.receiptReference;
    }
    public Staff getProcessedBy(){
        return this.staff;
    }
}
