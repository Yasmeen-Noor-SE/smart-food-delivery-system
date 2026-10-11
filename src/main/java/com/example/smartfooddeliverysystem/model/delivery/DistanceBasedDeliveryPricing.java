package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class DistanceBasedDeliveryPricing implements DeliveryPricingStrategy {
    private final BigDecimal baseFee;
    private final BigDecimal ratePerKm;

    public DistanceBasedDeliveryPricing(BigDecimal baseFee, BigDecimal ratePerKm) {
        this.baseFee = nonNegative(baseFee);
        this.ratePerKm = nonNegative(ratePerKm);
    }

    @Override public BigDecimal calculateFee(double distanceKm) {
        if (!Double.isFinite(distanceKm) || distanceKm < 0) {
            throw new IllegalArgumentException("Invalid delivery distance");
        }
        return baseFee.add(ratePerKm.multiply(BigDecimal.valueOf(distanceKm)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        Objects.requireNonNull(value, "Delivery rate is required");
        if (value.signum() < 0) throw new IllegalArgumentException("Delivery rates cannot be negative");
        return value;
    }
}
