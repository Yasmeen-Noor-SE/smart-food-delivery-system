package com.example.smartfooddeliverysystem.model.promotion;

import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import java.math.BigDecimal;
import java.util.Objects;

public final class FreeDeliveryDiscountStrategy implements DiscountStrategy {
    private final PricingSettings settings;

    public FreeDeliveryDiscountStrategy(PricingSettings settings) {
        this.settings = Objects.requireNonNull(settings);
    }

    @Override
    public BigDecimal calculateDiscount(BigDecimal foodSubtotal, BigDecimal standardDeliveryFee) {
        if (foodSubtotal == null || foodSubtotal.signum() < 0
                || standardDeliveryFee == null || standardDeliveryFee.signum() < 0)
            throw new IllegalArgumentException("Invalid discount amounts");
        return settings.freeDeliveryEnabled() && foodSubtotal.compareTo(settings.freeDeliveryThreshold()) >= 0
                ? standardDeliveryFee : BigDecimal.ZERO;
    }
}
