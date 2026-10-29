package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;
import java.util.Objects;

public final class ExpressDeliveryPricing implements DeliveryPricingStrategy {
    private final DeliveryPricingStrategy standard;
    private final BigDecimal surcharge;

    public ExpressDeliveryPricing(DeliveryPricingStrategy standard, BigDecimal surcharge) {
        this.standard = Objects.requireNonNull(standard);
        if (surcharge == null || surcharge.signum() < 0)
            throw new IllegalArgumentException("Invalid Express surcharge");
        this.surcharge = surcharge;
    }

    @Override
    public BigDecimal calculateFee(double distanceKm) {
        return standard.calculateFee(distanceKm).add(surcharge);
    }
}
