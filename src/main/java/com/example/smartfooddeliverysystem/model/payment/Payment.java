package com.example.smartfooddeliverysystem.model.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record Payment(Long id, Long orderId, PaymentMethod method, PaymentStatus status,
        BigDecimal amountDue, BigDecimal cashReceived, BigDecimal changeGiven,
        Long collectedByUserId, Instant createdAt, Instant paidAt) {
    public enum PaymentMethod { CASH }

    public enum PaymentStatus { UNPAID, PAID, CANCELLED }

    private static final BigDecimal MAX_AMOUNT=new BigDecimal("9999999999.99");

    public Payment {
        if(id!=null && id<=0 || orderId==null || orderId<=0)throw new IllegalArgumentException("Invalid payment or order ID");
        Objects.requireNonNull(method,"Payment method is required");
        Objects.requireNonNull(status,"Payment status is required");
        Objects.requireNonNull(createdAt,"Payment creation time is required");
        amountDue=money(amountDue);
        if(status==PaymentStatus.PAID){
            cashReceived=money(cashReceived);changeGiven=money(changeGiven);
            if(cashReceived.compareTo(amountDue)<0)throw new IllegalArgumentException("Cash received is less than the amount due");
            if(changeGiven.compareTo(cashReceived.subtract(amountDue))!=0)throw new IllegalArgumentException("Incorrect cash change");
            if(collectedByUserId==null || collectedByUserId<=0 || paidAt==null || paidAt.isBefore(createdAt))
                throw new IllegalArgumentException("A paid payment needs a valid collector and collection time");
        }else if(cashReceived!=null || changeGiven!=null || collectedByUserId!=null || paidAt!=null)
            throw new IllegalArgumentException("Unpaid or cancelled payments cannot contain collection details");
    }
    public static BigDecimal money(BigDecimal value){
        if(value==null || value.signum()<0 || value.scale()>2 || value.compareTo(MAX_AMOUNT)>0)
            throw new IllegalArgumentException("Enter a nonnegative amount with at most two decimal places, up to 9999999999.99");
        return value.setScale(2);
    }
    public BigDecimal changeFor(BigDecimal cash){
        BigDecimal received=money(cash);
        if(received.compareTo(amountDue)<0)throw new IllegalArgumentException("Cash is insufficient. The amount due is $"+amountDue.toPlainString());
        return received.subtract(amountDue);
    }
    public Payment collect(BigDecimal cash,Long collector,Instant at){
        if(status!=PaymentStatus.UNPAID)throw new IllegalArgumentException("Only an Unpaid payment can be collected");
        return new Payment(id,orderId,method,PaymentStatus.PAID,amountDue,money(cash),changeFor(cash),collector,createdAt,at);
    }
}
