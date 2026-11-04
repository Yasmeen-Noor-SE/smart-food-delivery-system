package com.example.smartfooddeliverysystem.model.promotion;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class PercentageDiscountStrategyTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }
    private PercentageDiscountStrategy strategy(BigDecimal cap) { return new PercentageDiscountStrategy(new Promotion(1L,2L,"SAVE",n("10"),BigDecimal.ZERO,cap,LocalDate.of(2026,12,31),true,0)); }

    @Test
    void testRejectsNullSubtotal() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(null).calculateDiscount(null,BigDecimal.ONE));
    }

    @Test
    void testRejectsNegativeSubtotal() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(null).calculateDiscount(n("-1"),BigDecimal.ONE));
    }

    @Test
    void testRejectsNullFee() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(null).calculateDiscount(BigDecimal.TEN,null));
    }

    @Test
    void testRejectsNegativeFee() throws Exception {
        assertThrows(IllegalArgumentException.class,()->strategy(null).calculateDiscount(BigDecimal.TEN,n("-1")));
    }

    @Test
    void testCalculatesPercentageAndRounds() throws Exception {
        assertEquals(n("1.01"),strategy(null).calculateDiscount(n("10.05"),BigDecimal.ONE));
    }

    @Test
    void testCapsDiscount() throws Exception {
        assertEquals(n("2.00"),strategy(n("2")).calculateDiscount(n("100"),BigDecimal.ONE));
    }

    @Test
    void testZeroSubtotalHasZeroDiscount() throws Exception {
        assertEquals(n("0.00"),strategy(null).calculateDiscount(BigDecimal.ZERO,BigDecimal.ONE));
    }
}

