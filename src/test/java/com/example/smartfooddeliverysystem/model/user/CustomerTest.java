package com.example.smartfooddeliverysystem.model.user;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class CustomerTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testPreservesRoleAndSpecificState() {
        Customer user=new Customer(1L,"email","hash","Sameera","1234567",true,NOW,"Street");
        assertEquals(User.Role.CUSTOMER,user.getRole());
        assertTrue(user.isActive());
        assertEquals("Street",user.getDefaultDeliveryAddress());
    }
}
