package com.example.smartfooddeliverysystem.model.user;

import java.time.LocalDateTime;

public class Admin extends User {

    public Admin(Long id, String email, String passwordHash, String fullName,
                 String phoneNumber, boolean active, LocalDateTime createdAt) {
        super(id, email, passwordHash, fullName, phoneNumber, Role.ADMIN, active, createdAt);
    }
}