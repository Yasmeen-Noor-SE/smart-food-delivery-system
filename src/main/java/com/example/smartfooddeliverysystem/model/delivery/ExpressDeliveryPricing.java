package com.example.smartfooddeliverysystem.model.delivery;
import java.math.BigDecimal;
public final class ExpressDeliveryPricing implements DeliveryPricingStrategy {
    private final BigDecimal surcharge;
    public ExpressDeliveryPricing(BigDecimal surcharge) {
        if(surcharge==null || surcharge.signum()<0) throw new IllegalArgumentException("Invalid Express surcharge");
        this.surcharge=surcharge;
    }
    @Override public BigDecimal calculateFee(double distanceKm) { return surcharge; }
}
