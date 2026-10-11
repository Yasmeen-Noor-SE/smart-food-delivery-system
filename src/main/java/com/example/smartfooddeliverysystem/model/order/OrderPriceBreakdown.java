package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm) {
    public OrderPriceBreakdown {
        foodSubtotal = money(foodSubtotal);
        deliveryFee = money(deliveryFee);
        if (distanceKm != null && (!Double.isFinite(distanceKm) || distanceKm < 0)) {
            throw new IllegalArgumentException("Invalid delivery distance");
        }
    }

    public BigDecimal totalAmount() { return foodSubtotal.add(deliveryFee); }

    private static BigDecimal money(BigDecimal amount) {
        Objects.requireNonNull(amount, "Amount is required");
        if (amount.signum() < 0) throw new IllegalArgumentException("Amount cannot be negative");
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
