package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class PricingSettingsTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }

    @Test
    void testRejectsNegativePrice() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("-1"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsExcessPrice() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("1000001"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsEqualTimes() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(11,0),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsStartSeconds() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0,1),LocalTime.of(13,0),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsEndSeconds() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0,1),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsStartNanos() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0,0,1),LocalTime.of(13,0),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsEndNanos() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0,0,1),n("1.5"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsLowMultiplier() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("0.99"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsHighMultiplier() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("10.01"),true,n("3"),true,n("50"),4));
    }

    @Test
    void testRejectsZeroThreshold() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("1.5"),true,n("3"),true,BigDecimal.ZERO,4));
    }

    @Test
    void testRejectsNegativeVersion() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new PricingSettings(n("5"),n("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),n("1.5"),true,n("3"),true,n("50"),-1));
    }

    @Test
    void testRoundsPrices() throws Exception {
        var value=new PricingSettings(n("5.005"),n("2"),false,LocalTime.NOON,LocalTime.MIDNIGHT,n("1.555"),false,n("3"),false,n("50"),0);
        assertEquals(n("5.01"),value.baseFee());
        assertEquals(n("1.56"),value.peakMultiplier());
    }
}
