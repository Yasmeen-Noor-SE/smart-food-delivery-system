package com.example.smartfooddeliverysystem.model.promotion;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import static org.junit.jupiter.api.Assertions.*;

class PromotionTest {
    private BigDecimal n(String value) { return new BigDecimal(value); }

    @Test
    void testRejectsMissingRestaurant() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,null,"SAVE",n("10"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsZeroRestaurant() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,0L,"SAVE",n("10"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsShortCode() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"AB",n("10"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsLongCode() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"A".repeat(25),n("10"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsInvalidCode() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"A B",n("10"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsNullPercentage() throws Exception {
        assertThrows(NullPointerException.class,()->new Promotion(8L,1L,"SAVE",null,n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsZeroPercentage() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",BigDecimal.ZERO,n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsExcessPercentage() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("101"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsRoundedZeroPercentage() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("0.001"),n("20"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsNullMinimum() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("10"),null,null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsNegativeMinimum() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("10"),n("-1"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsExcessMinimum() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("10"),n("1000001"),null,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsZeroCap() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("10"),n("20"),BigDecimal.ZERO,LocalDate.of(2026,12,31),true,4));
    }

    @Test
    void testRejectsNullExpiry() throws Exception {
        assertThrows(NullPointerException.class,()->new Promotion(8L,1L,"SAVE",n("10"),n("20"),null,null,true,4));
    }

    @Test
    void testRejectsNegativeVersion() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new Promotion(8L,1L,"SAVE",n("10"),n("20"),null,LocalDate.of(2026,12,31),true,-1));
    }

    @Test
    void testNormalizesCode() throws Exception {
        assertEquals("SAVE",Promotion.normalize(" save "));
        assertEquals("",Promotion.normalize(null));
    }

    @Test
    void testRoundsAmountsAndAcceptsLimits() throws Exception {
        Promotion value=new Promotion(8L,1L,"A".repeat(24),n("100"),n("1000000"),n("1.005"),LocalDate.of(2026,12,31),true,0);
        assertEquals(n("1.01"),value.maximumDiscount());
        assertEquals(n("100.00"),value.percentage());
    }
}

