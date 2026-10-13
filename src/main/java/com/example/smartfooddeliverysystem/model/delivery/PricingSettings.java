package com.example.smartfooddeliverysystem.model.delivery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.Objects;


public record PricingSettings(BigDecimal baseFee, BigDecimal ratePerKm, boolean peakEnabled,
        LocalTime peakStart, LocalTime peakEnd, BigDecimal peakMultiplier,
        boolean expressEnabled, BigDecimal expressSurcharge,
        boolean freeDeliveryEnabled, BigDecimal freeDeliveryThreshold, long version) {
    public PricingSettings {
        baseFee=money(baseFee); ratePerKm=money(ratePerKm); expressSurcharge=money(expressSurcharge);
        freeDeliveryThreshold=money(freeDeliveryThreshold);
        Objects.requireNonNull(peakStart,"Peak start time is required");
        Objects.requireNonNull(peakEnd,"Peak end time is required");
        if(peakStart.equals(peakEnd)) throw new IllegalArgumentException("Peak start and end must differ");
        if(peakStart.getSecond()!=0 || peakEnd.getSecond()!=0 || peakStart.getNano()!=0 || peakEnd.getNano()!=0)
            throw new IllegalArgumentException("Use whole minutes for peak hours");
        Objects.requireNonNull(peakMultiplier,"Peak multiplier is required");
        if(peakMultiplier.compareTo(BigDecimal.ONE)<0 || peakMultiplier.compareTo(BigDecimal.TEN)>0)
            throw new IllegalArgumentException("Peak multiplier must be between 1 and 10");
        peakMultiplier=peakMultiplier.setScale(2,RoundingMode.HALF_UP);
        if(freeDeliveryThreshold.signum()<=0)
            throw new IllegalArgumentException("Free delivery threshold must be greater than zero");
        if(version<0) throw new IllegalArgumentException("Invalid settings version");
    }
    private static BigDecimal money(BigDecimal value) {
        Objects.requireNonNull(value,"Price is required");
        if(value.signum()<0 || value.compareTo(new BigDecimal("1000000"))>0)
            throw new IllegalArgumentException("Prices must be between 0 and 1,000,000");
        return value.setScale(2,RoundingMode.HALF_UP);
    }
}
