package com.example.smartfooddeliverysystem.model.menu;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class MenuItemTest {
    private static final Instant NOW=Instant.parse("2026-11-04T10:04:11Z");

    @Test
    void testPreservesMenuSnapshot() {
        MenuItem value=new MenuItem(1L,2L,"Kufta","Description",BigDecimal.TEN,"image",false,true,NOW);
        assertEquals(1L,value.getId());
        assertEquals(2L,value.getRestaurantId());
        assertEquals("Kufta",value.getName());
        assertEquals("Description",value.getDescription());
        assertEquals(BigDecimal.TEN,value.getPrice());
        assertEquals("image",value.getImageUrl());
        assertFalse(value.isAvailable());
        assertTrue(value.isActive());
        assertEquals(NOW,value.getCreatedAt());
    }
}

