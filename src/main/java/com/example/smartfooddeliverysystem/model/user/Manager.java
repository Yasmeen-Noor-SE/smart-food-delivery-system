package com.example.smartfooddeliverysystem.model.user;

import java.time.Instant;

public class Manager extends User {

    private Long restaurantId;

    public Manager(Long id, String email, String passwordHash, String fullName,
                   String phoneNumber, boolean active, Instant createdAt,
                   Long restaurantId) {
        super(id, email, passwordHash, fullName, phoneNumber, Role.MANAGER, active, createdAt);
        this.restaurantId = restaurantId;
    }

    public Long getRestaurantId() {
        return restaurantId;
    }
}
