package com.example.smartfooddeliverysystem.model.restaurant;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class RestaurantTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testPreservesRestaurantSnapshot() {
        Restaurant value=new Restaurant(1L,7L,"Kitchen","Street","City",31,35,Restaurant.RestaurantStatus.APPROVED,"proof","icon",true,5,BigDecimal.TEN,NOW);
        assertEquals(1L,value.getId());
        assertEquals(7L,value.getManagerId());
        assertEquals("Kitchen",value.getName());
        assertEquals("Street",value.getStreet());
        assertEquals("City",value.getCity());
        assertEquals(31,value.getLatitude());
        assertEquals(35,value.getLongitude());
        assertEquals(Restaurant.RestaurantStatus.APPROVED,value.getStatus());
        assertEquals("proof",value.getProofUrl());
        assertEquals("icon",value.getIconUrl());
        assertTrue(value.isOpen());
        assertEquals(5,value.getDeliveryZoneRadiusKm());
        assertEquals(BigDecimal.TEN,value.getMinimumOrderValue());
        assertEquals(NOW,value.getCreatedAt());
    }
}
