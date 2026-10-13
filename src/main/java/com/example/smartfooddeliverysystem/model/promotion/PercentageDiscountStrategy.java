package com.example.smartfooddeliverysystem.model.promotion;
import java.math.BigDecimal;
import java.math.RoundingMode;
public final class PercentageDiscountStrategy implements DiscountStrategy {
    private final Promotion promotion;
    public PercentageDiscountStrategy(Promotion promotion) { this.promotion=java.util.Objects.requireNonNull(promotion); }
    public BigDecimal calculateDiscount(BigDecimal subtotal) {
        if(subtotal==null || subtotal.signum()<0) throw new IllegalArgumentException("Invalid food subtotal");
        BigDecimal discount=subtotal.multiply(promotion.percentage()).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP);
        if(promotion.maximumDiscount()!=null) discount=discount.min(promotion.maximumDiscount());
        return discount.min(subtotal);
    }
}
