package com.example.smartfooddeliverysystem.model.user;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class AdminTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testPreservesRoleAndSpecificState() {
        Admin user=new Admin(1L,"email","hash","Samah","1234567",true,NOW);
        assertEquals(User.Role.ADMIN,user.getRole());
        assertTrue(user.isActive());

    }
}
