package com.example.smartfooddeliverysystem.model.promotion;
import java.math.BigDecimal;
public interface DiscountStrategy { BigDecimal calculateDiscount(BigDecimal foodSubtotal); }
