package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class DistanceBasedDeliveryPricingTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }

    @Test
    void testCalculatesBasePlusDistanceAndRoundsHalfUp() throws Exception {
        assertEquals(n("8.02"),new DistanceBasedDeliveryPricing(n("5"),n("1.005")).calculateFee(3));
    }

    @Test
    void testZeroDistanceChargesOnlyBase() throws Exception {
        assertEquals(n("5.00"),new DistanceBasedDeliveryPricing(n("5"),BigDecimal.ZERO).calculateFee(0));
    }

    @Test
    void testRejectsNanDistance() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new DistanceBasedDeliveryPricing(BigDecimal.ONE,BigDecimal.ONE).calculateFee(Double.NaN));
    }

    @Test
    void testRejectsNegativeDistance() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new DistanceBasedDeliveryPricing(BigDecimal.ONE,BigDecimal.ONE).calculateFee(-1));
    }

    @Test
    void testRejectsNegativeBase() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new DistanceBasedDeliveryPricing(n("-1"),BigDecimal.ONE));
    }

    @Test
    void testRejectsNegativeRate() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new DistanceBasedDeliveryPricing(BigDecimal.ONE,n("-1")));
    }
}
