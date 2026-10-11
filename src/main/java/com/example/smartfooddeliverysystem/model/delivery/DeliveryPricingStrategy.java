package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;

public interface DeliveryPricingStrategy {
    BigDecimal calculateFee(double distanceKm);
}
