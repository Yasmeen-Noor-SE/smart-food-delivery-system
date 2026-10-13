package com.example.smartfooddeliverysystem.model.delivery;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;


public final class PeakHourDeliveryPricing implements DeliveryPricingStrategy {
    private final PricingSettings settings;
    private final DeliveryPricingStrategy normal;
    private final LocalTime time;
    public PeakHourDeliveryPricing(PricingSettings settings, DeliveryPricingStrategy normal, LocalTime time) {
        this.settings=settings; this.normal=normal; this.time=time;
    }
    public boolean applies() {
        if(!settings.peakEnabled()) return false;
        return settings.peakStart().isBefore(settings.peakEnd())
                ? !time.isBefore(settings.peakStart()) && time.isBefore(settings.peakEnd())
                : !time.isBefore(settings.peakStart()) || time.isBefore(settings.peakEnd());
    }
    @Override public BigDecimal calculateFee(double distanceKm) {
        return applies()?normal.calculateFee(distanceKm).multiply(settings.peakMultiplier().subtract(BigDecimal.ONE))
                .setScale(2,RoundingMode.HALF_UP):new BigDecimal("0.00");
    }
}
