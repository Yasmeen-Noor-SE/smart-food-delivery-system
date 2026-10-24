package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Role;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;

public final class ManagerAccessService {
    private final RestaurantRepository restaurants;
    public ManagerAccessService(RestaurantRepository restaurants) { this.restaurants = restaurants; }
    public Restaurant application(User manager) {
        if (manager == null || manager.getId() == null || !manager.isActive() || manager.getRole() != Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required.");
        return restaurants.findByManagerId(manager.getId()).orElseThrow(() -> new IllegalStateException("No restaurant application is linked to this account."));
    }
    public Restaurant approved(User manager) {
        Restaurant restaurant = application(manager);
        if (restaurant.getStatus() != RestaurantStatus.APPROVED)
            throw new IllegalStateException("Your restaurant must be approved before using the manager workspace.");
        return restaurant;
    }
}
