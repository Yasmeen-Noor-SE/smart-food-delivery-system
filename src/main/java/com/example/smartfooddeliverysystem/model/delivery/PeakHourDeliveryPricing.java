package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.Objects;

public final class PeakHourDeliveryPricing implements DeliveryPricingStrategy {
    private final PricingSettings settings;
    private final DeliveryPricingStrategy normal;
    private final LocalTime time;

    public PeakHourDeliveryPricing(PricingSettings settings, DeliveryPricingStrategy normal, LocalTime time) {
        this.settings = Objects.requireNonNull(settings);
        this.normal = Objects.requireNonNull(normal);
        this.time = Objects.requireNonNull(time);
    }

    public boolean applies() {
        if (!settings.peakEnabled()) return false;
        return settings.peakStart().isBefore(settings.peakEnd())
                ? !time.isBefore(settings.peakStart()) && time.isBefore(settings.peakEnd())
                : !time.isBefore(settings.peakStart()) || time.isBefore(settings.peakEnd());
    }

    @Override
    public BigDecimal calculateFee(double distanceKm) {
        BigDecimal fee = normal.calculateFee(distanceKm);
        return applies() ? fee.multiply(settings.peakMultiplier()).setScale(2, RoundingMode.HALF_UP) : fee;
    }
}
