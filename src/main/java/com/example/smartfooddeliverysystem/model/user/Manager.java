package com.example.smartfooddeliverysystem.model.user;

import java.time.LocalDateTime;

public class Manager extends User {

    private Long restaurantId;

    public Manager(Long id, String email, String passwordHash, String fullName,
                   String phoneNumber, boolean active, LocalDateTime createdAt,
                   Long restaurantId) {
        super(id, email, passwordHash, fullName, phoneNumber, Role.MANAGER, active, createdAt);
        this.restaurantId = restaurantId;
    }

    public Long getRestaurantId() {
        return restaurantId;
    }
}