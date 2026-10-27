package com.example.smartfooddeliverysystem.model.user;

import java.time.Instant;

public class Admin extends User {

    public Admin(Long id, String email, String passwordHash, String fullName,
                 String phoneNumber, boolean active, Instant createdAt) {
        super(id, email, passwordHash, fullName, phoneNumber, Role.ADMIN, active, createdAt);
    }
}
