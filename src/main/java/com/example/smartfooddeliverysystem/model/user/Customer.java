package com.example.smartfooddeliverysystem.model.user;

import java.time.LocalDateTime;

public class Customer extends User {

    private String defaultDeliveryAddress;

    public Customer(Long id, String email, String passwordHash, String fullName,
                    String phoneNumber, boolean active, LocalDateTime createdAt,
                    String defaultDeliveryAddress) {
        super(id, email, passwordHash, fullName, phoneNumber, Role.CUSTOMER, active, createdAt);
        this.defaultDeliveryAddress = defaultDeliveryAddress;
    }

    public String getDefaultDeliveryAddress() {
        return defaultDeliveryAddress;
    }
}