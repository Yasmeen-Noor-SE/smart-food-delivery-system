package com.example.smartfooddeliverysystem.model.promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class PercentageDiscountStrategy implements DiscountStrategy {
    private final Promotion promotion;

    public PercentageDiscountStrategy(Promotion promotion) {
        this.promotion = Objects.requireNonNull(promotion);
    }

    @Override
    public BigDecimal calculateDiscount(BigDecimal foodSubtotal, BigDecimal standardDeliveryFee) {
        if (foodSubtotal == null || foodSubtotal.signum() < 0
                || standardDeliveryFee == null || standardDeliveryFee.signum() < 0)
            throw new IllegalArgumentException("Invalid discount amounts");
        BigDecimal discount = foodSubtotal.multiply(promotion.percentage())
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        if (promotion.maximumDiscount() != null) discount = discount.min(promotion.maximumDiscount());
        return discount.min(foodSubtotal);
    }
}
