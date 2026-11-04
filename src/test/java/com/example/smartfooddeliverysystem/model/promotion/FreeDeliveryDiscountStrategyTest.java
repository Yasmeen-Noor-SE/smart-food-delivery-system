package com.example.smartfooddeliverysystem.model.promotion;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;

class FreeDeliveryDiscountStrategyTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }
    private FreeDeliveryDiscountStrategy strategy(boolean enabled) { return new FreeDeliveryDiscountStrategy(new PricingSettings(n("5"),n("2"),false,LocalTime.NOON,LocalTime.MIDNIGHT,BigDecimal.ONE,true,n("3"),enabled,n("50"),0)); }

    @Test
    void testRejectsNullSubtotal() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(true).calculateDiscount(null,BigDecimal.ONE));
    }

    @Test
    void testRejectsNegativeSubtotal() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(true).calculateDiscount(n("-1"),BigDecimal.ONE));
    }

    @Test
    void testRejectsNullFee() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(true).calculateDiscount(BigDecimal.TEN,null));
    }

    @Test
    void testRejectsNegativeFee() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(true).calculateDiscount(BigDecimal.TEN,n("-1")));
    }

    @Test
    void testBelowThreshold() throws Exception {
        assertEquals(BigDecimal.ZERO,strategy(true).calculateDiscount(n("49.99"),n("5")));
    }

    @Test
    void testExactThreshold() throws Exception {
        assertEquals(n("5"),strategy(true).calculateDiscount(n("50"),n("5")));
    }

    @Test
    void testDisabledThreshold() throws Exception {
        assertEquals(BigDecimal.ZERO,strategy(false).calculateDiscount(n("100"),n("5")));
    }
}
