package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.promotion.*;
import com.example.smartfooddeliverysystem.repository.PricingSettingsRepository;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import java.math.BigDecimal;
import java.util.Objects;


public final class OrderPricingService {
    private final PricingSettingsRepository settings;
    private final PromotionService promotions;
    private final ApplicationTime time;
    public OrderPricingService(PricingSettingsRepository settings,PromotionService promotions,ApplicationTime time) {
        this.settings=Objects.requireNonNull(settings);this.promotions=Objects.requireNonNull(promotions);this.time=Objects.requireNonNull(time);
    }
    public PricingSettings settings(){return settings.get();}
    public OrderPriceBreakdown price(Long restaurantId,BigDecimal subtotal,double distance,DeliveryType type,String code) {
        PricingSettings s=settings.get();
        Objects.requireNonNull(type,"Choose a delivery type");
        if(type==DeliveryType.EXPRESS && !s.expressEnabled())throw new OrderValidationException("Express delivery is currently disabled. Choose Standard.");
        DeliveryPricingStrategy normal=new DistanceBasedDeliveryPricing(s.baseFee(),s.ratePerKm());
        BigDecimal fee=normal.calculateFee(distance);
        BigDecimal peak=new PeakHourDeliveryPricing(s,normal,time.now().atZone(time.zone()).toLocalTime()).calculateFee(distance);
        BigDecimal express=type==DeliveryType.EXPRESS?new ExpressDeliveryPricing(s.expressSurcharge()).calculateFee(distance):BigDecimal.ZERO;
        BigDecimal free=s.freeDeliveryEnabled() && subtotal.compareTo(s.freeDeliveryThreshold())>=0?fee:BigDecimal.ZERO;
        BigDecimal discount=BigDecimal.ZERO;String applied=null;Promotion promotion=null;
        if(code!=null && !code.isBlank()) {
            Promotion p=promotions.redeem(code,restaurantId,subtotal);
            discount=new PercentageDiscountStrategy(p).calculateDiscount(subtotal);applied=p.code();promotion=p;
        }
        return new OrderPriceBreakdown(subtotal,fee,distance,discount,free,peak,express,type,applied,
                s.expressEnabled(),s.freeDeliveryEnabled()?s.freeDeliveryThreshold():null,
                new OrderPriceBreakdown.PricingRevision(s.version(),promotion==null?null:promotion.id(),promotion==null?null:promotion.version()));
    }
}
