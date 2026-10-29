package com.example.smartfooddeliverysystem.model.user;

import java.time.Instant;

public class User {
    public enum Role {
        CUSTOMER,
        MANAGER,
        ADMIN
    }


    private Long id;
    private String email;
    private String passwordHash;
    private String fullName;
    private String phoneNumber;
    private Role role;
    private boolean active;
    private Instant createdAt;

    public User(Long id, String email, String passwordHash, String fullName,
                String phoneNumber, Role role, boolean active, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.role = role;
        this.active = active;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
