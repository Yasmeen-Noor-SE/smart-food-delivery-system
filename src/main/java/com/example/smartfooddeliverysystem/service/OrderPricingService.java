package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.promotion.*;
import com.example.smartfooddeliverysystem.repository.*;

import java.math.BigDecimal;
import java.util.Objects;

public class OrderPricingService {
    private DeliveryPricingStrategy deliveryPricing;
    private DiscountStrategy discountStrategy;
    private final PromotionService promotions;
    private final SettingsRepository fulfillment;
    private final ApplicationTime time;
    public OrderPricingService(DeliveryPricingStrategy pricing,SettingsRepository settings,PromotionService promotions,ApplicationTime time) {this.deliveryPricing=pricing;this.fulfillment=Objects.requireNonNull(settings);this.promotions=promotions;this.time=Objects.requireNonNull(time);}
    public synchronized void setDeliveryPricingStrategy(DeliveryPricingStrategy strategy) {
        deliveryPricing = Objects.requireNonNull(strategy, "Delivery pricing strategy is required");
    }
    public synchronized BigDecimal calculateDeliveryFee(double distance) {
        if (deliveryPricing == null) {
            throw new IllegalStateException("Delivery pricing strategy is not configured");
        }
        return deliveryPricing.calculateFee(distance);
    }
    public synchronized void setDiscountStrategy(DiscountStrategy strategy) {
        discountStrategy = Objects.requireNonNull(strategy, "Discount strategy is required");
    }
    public synchronized BigDecimal calculateDiscount(BigDecimal subtotal, BigDecimal deliveryFee) {
        if (discountStrategy == null) {
            throw new IllegalStateException("Discount strategy is not configured");
        }
        return discountStrategy.calculateDiscount(subtotal, deliveryFee);
    }
    public PricingSettings getPricingSettings() {
        if (promotions == null) {
            throw new IllegalStateException("Configurable pricing is not configured");
        }
        return fulfillment.getPricing();
    }
    public synchronized OrderPriceBreakdown price(Long restaurantId, BigDecimal subtotal, double distance,
                                                  OrderType type, String promoCode) {
        DeliveryPricingStrategy previousPricing = deliveryPricing;
        DiscountStrategy previousDiscount = discountStrategy;
        try {
            PricingSettings settings = getPricingSettings();
            Objects.requireNonNull(type, "Choose a delivery type");
            if (type == OrderType.EXPRESS && !settings.expressEnabled()) {
                throw new IllegalArgumentException("Express delivery is currently disabled. Choose Standard.");
            }

            DeliveryPricingStrategy distancePricing = new DistanceBasedDeliveryPricing(
                    settings.baseFee(), settings.ratePerKm());
            setDeliveryPricingStrategy(distancePricing);
            BigDecimal baseDeliveryFee = calculateDeliveryFee(distance);

            DeliveryPricingStrategy peakPricing = new PeakHourDeliveryPricing(
                    settings, distancePricing, time.now().atZone(time.zone()).toLocalTime());
            setDeliveryPricingStrategy(peakPricing);
            BigDecimal standardDeliveryFee = calculateDeliveryFee(distance);

            if (type == OrderType.EXPRESS) {
                setDeliveryPricingStrategy(new ExpressDeliveryPricing(peakPricing, settings.expressSurcharge()));
            }
            BigDecimal finalDeliveryFee = calculateDeliveryFee(distance);
            BigDecimal peakSurcharge = standardDeliveryFee.subtract(baseDeliveryFee);
            BigDecimal expressSurcharge = finalDeliveryFee.subtract(standardDeliveryFee);

            setDiscountStrategy(new FreeDeliveryDiscountStrategy(settings));
            BigDecimal freeDeliverySaving = calculateDiscount(subtotal, baseDeliveryFee);

            BigDecimal foodDiscount = BigDecimal.ZERO;
            String appliedCode = null;
            Promotion promotion = null;
            if (promoCode != null && !promoCode.isBlank()) {
                promotion = promotions.redeem(promoCode, restaurantId, subtotal);
                setDiscountStrategy(new PercentageDiscountStrategy(promotion));
                foodDiscount = calculateDiscount(subtotal, baseDeliveryFee);
                appliedCode = promotion.code();
            }

            BigDecimal freeDeliveryThreshold = settings.freeDeliveryEnabled()
                    ? settings.freeDeliveryThreshold() : null;
            OrderPriceBreakdown.PricingRevision revision = new OrderPriceBreakdown.PricingRevision(
                    settings.version(),
                    promotion == null ? null : promotion.id(),
                    promotion == null ? null : promotion.version());

            return new OrderPriceBreakdown(subtotal, baseDeliveryFee, distance, foodDiscount,
                    freeDeliverySaving, peakSurcharge, expressSurcharge, type, appliedCode,
                    settings.expressEnabled(), freeDeliveryThreshold, revision);
        } finally {
            deliveryPricing = previousPricing;
            discountStrategy = previousDiscount;
        }
    }
}
