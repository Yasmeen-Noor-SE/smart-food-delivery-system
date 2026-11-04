package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExpressDeliveryPricingTest {
    @Test
    void testRejectsNullSurcharge() {
        assertThrows(IllegalArgumentException.class, () -> new ExpressDeliveryPricing(distance -> BigDecimal.ONE, null));
    }

    @Test
    void testAddsSurchargeToDelegatedFee() {
        DeliveryPricingStrategy base=mock(DeliveryPricingStrategy.class);
        when(base.calculateFee(3)).thenReturn(new BigDecimal("8.00"));
        assertEquals(new BigDecimal("11.00"),new ExpressDeliveryPricing(base,new BigDecimal("3.00")).calculateFee(3));
        verify(base).calculateFee(3);
    }

    @Test
    void testRejectsNegativeSurcharge() {
        assertThrows(IllegalArgumentException.class,()->new ExpressDeliveryPricing(distance->BigDecimal.ONE,new BigDecimal("-1")));
    }

    @Test
    void testAllowsZeroSurcharge() {
        assertEquals(BigDecimal.ONE,new ExpressDeliveryPricing(distance->BigDecimal.ONE,BigDecimal.ZERO).calculateFee(0));
    }

}

