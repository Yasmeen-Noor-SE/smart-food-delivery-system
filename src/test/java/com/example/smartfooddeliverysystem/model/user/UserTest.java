package com.example.smartfooddeliverysystem.model.user;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class UserTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testPreservesAccountSnapshot() {
        User user=new User(1L,"email","hash","Sameera","1234567",User.Role.CUSTOMER,false,NOW);
        assertEquals(1L,user.getId());
        assertEquals("email",user.getEmail());
        assertEquals("hash",user.getPasswordHash());
        assertEquals("Sameera",user.getFullName());
        assertEquals("1234567",user.getPhoneNumber());
        assertEquals(User.Role.CUSTOMER,user.getRole());
        assertFalse(user.isActive());
        assertEquals(NOW,user.getCreatedAt());
    }
}
