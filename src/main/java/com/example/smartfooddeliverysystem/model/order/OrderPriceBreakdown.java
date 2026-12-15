package com.example.smartfooddeliverysystem.model.order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm,
        BigDecimal foodDiscount, BigDecimal freeDeliverySaving, BigDecimal peakSurcharge,
        BigDecimal expressSurcharge, com.example.smartfooddeliverysystem.model.order.Order.OrderType deliveryType,
        String promoCode, boolean expressAvailable, BigDecimal freeDeliveryThreshold, PricingRevision revision) {
    public record PricingRevision(long settingsVersion, Long promotionId, Long promotionVersion) {
        public PricingRevision {
            if(settingsVersion<0 || (promotionId==null)!=(promotionVersion==null)
                    || (promotionId!=null && (promotionId<=0 || promotionVersion<0)))
                throw new IllegalArgumentException("Invalid pricing revision");
        }
    }
    public OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm,
            BigDecimal foodDiscount, BigDecimal freeDeliverySaving, BigDecimal peakSurcharge,
            BigDecimal expressSurcharge, com.example.smartfooddeliverysystem.model.order.Order.OrderType deliveryType,
            String promoCode, boolean expressAvailable, BigDecimal freeDeliveryThreshold) {
        this(foodSubtotal,deliveryFee,distanceKm,foodDiscount,freeDeliverySaving,peakSurcharge,
                expressSurcharge,deliveryType,promoCode,expressAvailable,freeDeliveryThreshold,null);
    }
    public static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_COMPONENT_AMOUNT = new BigDecimal("9999999999.99");

    public OrderPriceBreakdown(BigDecimal foodSubtotal, BigDecimal deliveryFee, Double distanceKm) {
        this(foodSubtotal,deliveryFee,distanceKm,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,
                com.example.smartfooddeliverysystem.model.order.Order.OrderType.STANDARD,null,true,null);
    }
    public OrderPriceBreakdown {
        foodSubtotal = money(foodSubtotal);
        deliveryFee = money(deliveryFee);
        foodDiscount=money(foodDiscount); freeDeliverySaving=money(freeDeliverySaving);
        peakSurcharge=money(peakSurcharge); expressSurcharge=money(expressSurcharge);
        Objects.requireNonNull(deliveryType,"Delivery type is required");
        if(deliveryType==OrderType.SCHEDULED)throw new IllegalArgumentException("Scheduled orders use Standard delivery pricing");
        if(foodDiscount.compareTo(foodSubtotal)>0 || freeDeliverySaving.compareTo(deliveryFee)>0)
            throw new IllegalArgumentException("Discount exceeds its charge");
        if(deliveryType==com.example.smartfooddeliverysystem.model.order.Order.OrderType.STANDARD && expressSurcharge.signum()!=0)
            throw new IllegalArgumentException("Standard delivery cannot have an Express surcharge");
        if(freeDeliveryThreshold!=null) freeDeliveryThreshold=money(freeDeliveryThreshold);
        BigDecimal total = foodSubtotal.subtract(foodDiscount).add(deliveryFee).subtract(freeDeliverySaving).add(peakSurcharge).add(expressSurcharge);
        if (total.compareTo(MAX_ORDER_TOTAL) > 0)
            throw new IllegalArgumentException("Order total is too large. Reduce the quantities before continuing.");
        if (distanceKm != null && (!Double.isFinite(distanceKm) || distanceKm < 0)) {
            throw new IllegalArgumentException("Invalid delivery distance");
        }
    }

    public BigDecimal totalAmount() {
        return foodSubtotal.subtract(foodDiscount).add(deliveryFee).subtract(freeDeliverySaving)
                .add(peakSurcharge).add(expressSurcharge);
    }
    public BigDecimal finalDeliveryFee() { return deliveryFee.subtract(freeDeliverySaving).add(peakSurcharge).add(expressSurcharge); }
    public boolean sameBill(OrderPriceBreakdown other) {
        return other != null
                && foodSubtotal.compareTo(other.foodSubtotal) == 0
                && deliveryFee.compareTo(other.deliveryFee) == 0
                && Objects.equals(distanceKm, other.distanceKm)
                && foodDiscount.compareTo(other.foodDiscount) == 0
                && freeDeliverySaving.compareTo(other.freeDeliverySaving) == 0
                && peakSurcharge.compareTo(other.peakSurcharge) == 0
                && expressSurcharge.compareTo(other.expressSurcharge) == 0
                && deliveryType == other.deliveryType
                && Objects.equals(promoCode, other.promoCode);
    }

    private static BigDecimal money(BigDecimal amount) {
        Objects.requireNonNull(amount, "Amount is required");
        if (amount.signum() < 0) throw new IllegalArgumentException("Amount cannot be negative");
        if (amount.compareTo(MAX_COMPONENT_AMOUNT) > 0)
            throw new IllegalArgumentException("Order amount is too large. Reduce the quantities before continuing.");
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
