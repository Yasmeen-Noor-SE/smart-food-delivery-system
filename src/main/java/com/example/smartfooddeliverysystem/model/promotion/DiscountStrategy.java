package com.example.smartfooddeliverysystem.model.promotion;

import java.math.BigDecimal;

@FunctionalInterface
public interface DiscountStrategy {
    BigDecimal calculateDiscount(BigDecimal foodSubtotal, BigDecimal standardDeliveryFee);
}
