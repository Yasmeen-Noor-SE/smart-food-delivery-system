package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm,
        BigDecimal foodDiscount, BigDecimal freeDeliverySaving, BigDecimal peakSurcharge,
        BigDecimal expressSurcharge, com.example.smartfooddeliverysystem.model.delivery.DeliveryType deliveryType,
        String promoCode, boolean expressAvailable, BigDecimal freeDeliveryThreshold) {
    public OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm) {
        this(foodSubtotal,deliveryFee,distanceKm,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,
                com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD,null,true,null);
    }
    public OrderPriceBreakdown {
        foodSubtotal = money(foodSubtotal);
        deliveryFee = money(deliveryFee);
        foodDiscount=money(foodDiscount); freeDeliverySaving=money(freeDeliverySaving);
        peakSurcharge=money(peakSurcharge); expressSurcharge=money(expressSurcharge);
        Objects.requireNonNull(deliveryType,"Delivery type is required");
        if(foodDiscount.compareTo(foodSubtotal)>0 || freeDeliverySaving.compareTo(deliveryFee)>0)
            throw new IllegalArgumentException("Discount exceeds its charge");
        if(deliveryType==com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD && expressSurcharge.signum()!=0)
            throw new IllegalArgumentException("Standard delivery cannot have an Express surcharge");
        if(freeDeliveryThreshold!=null) freeDeliveryThreshold=money(freeDeliveryThreshold);
        if (distanceKm != null && (!Double.isFinite(distanceKm) || distanceKm < 0)) {
            throw new IllegalArgumentException("Invalid delivery distance");
        }
    }

    public BigDecimal totalAmount() {
        return foodSubtotal.subtract(foodDiscount).add(deliveryFee).subtract(freeDeliverySaving)
                .add(peakSurcharge).add(expressSurcharge);
    }
    public BigDecimal finalDeliveryFee() { return deliveryFee.subtract(freeDeliverySaving).add(peakSurcharge).add(expressSurcharge); }
    public boolean sameBill(OrderPriceBreakdown other) {
        return other!=null && foodSubtotal.equals(other.foodSubtotal) && deliveryFee.equals(other.deliveryFee)
                && Objects.equals(distanceKm,other.distanceKm) && foodDiscount.equals(other.foodDiscount)
                && freeDeliverySaving.equals(other.freeDeliverySaving) && peakSurcharge.equals(other.peakSurcharge)
                && expressSurcharge.equals(other.expressSurcharge) && deliveryType==other.deliveryType
                && Objects.equals(promoCode,other.promoCode);
    }

    private static BigDecimal money(BigDecimal amount) {
        Objects.requireNonNull(amount, "Amount is required");
        if (amount.signum() < 0) throw new IllegalArgumentException("Amount cannot be negative");
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
