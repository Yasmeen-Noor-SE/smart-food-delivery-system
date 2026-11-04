package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class PeakHourDeliveryPricingTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }
    private PeakHourDeliveryPricing pricing(boolean enabled,int start,int end,LocalTime time) {
        PricingSettings settings=new PricingSettings(n("5"),n("2"),enabled,LocalTime.of(start,0),LocalTime.of(end,0),n("1.5"),true,n("3"),false,n("50"),0);
        return new PeakHourDeliveryPricing(settings,distance->n("10.01"),time);
    }

    @Test
    void testBeforeBoundary() throws Exception {
        var pricing=pricing(true,11,13,LocalTime.of(10,0));
        assertEquals(false,pricing.applies());
        assertEquals(n("10.01"),pricing.calculateFee(3));
    }

    @Test
    void testStartBoundary() throws Exception {
        var pricing=pricing(true,11,13,LocalTime.of(11,0));
        assertEquals(true,pricing.applies());
        assertEquals(n("15.02"),pricing.calculateFee(3));
    }

    @Test
    void testEndBoundary() throws Exception {
        var pricing=pricing(true,11,13,LocalTime.of(13,0));
        assertEquals(false,pricing.applies());
        assertEquals(n("10.01"),pricing.calculateFee(3));
    }

    @Test
    void testOvernightStartBoundary() throws Exception {
        var pricing=pricing(true,22,6,LocalTime.of(22,0));
        assertEquals(true,pricing.applies());
        assertEquals(n("15.02"),pricing.calculateFee(3));
    }

    @Test
    void testOvernightEarlyBoundary() throws Exception {
        var pricing=pricing(true,22,6,LocalTime.of(3,0));
        assertEquals(true,pricing.applies());
        assertEquals(n("15.02"),pricing.calculateFee(3));
    }

    @Test
    void testOvernightEndBoundary() throws Exception {
        var pricing=pricing(true,22,6,LocalTime.of(6,0));
        assertEquals(false,pricing.applies());
        assertEquals(n("10.01"),pricing.calculateFee(3));
    }

    @Test
    void testOvernightDayBoundary() throws Exception {
        var pricing=pricing(true,22,6,LocalTime.of(12,0));
        assertEquals(false,pricing.applies());
        assertEquals(n("10.01"),pricing.calculateFee(3));
    }

    @Test
    void testDisabledPeakUsesNormalFee() throws Exception {
        assertFalse(pricing(false,11,13,LocalTime.NOON).applies());
    }
}

