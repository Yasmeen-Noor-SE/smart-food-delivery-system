package com.example.smartfooddeliverysystem.model.user;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class ManagerTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testPreservesRoleAndSpecificState() {
        Manager user=new Manager(1L,"email","hash","Sally","1234567",true,NOW,7L);
        assertEquals(User.Role.MANAGER,user.getRole());
        assertTrue(user.isActive());
        assertEquals(7L,user.getRestaurantId());
    }
}