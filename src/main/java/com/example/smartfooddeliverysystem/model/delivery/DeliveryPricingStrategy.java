package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;

@FunctionalInterface
public interface DeliveryPricingStrategy {
    BigDecimal calculateFee(double distanceKm);
}
