package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Manager;

import java.util.List;
import java.util.Optional;

public interface RestaurantRepository {

    // Creates the Manager user AND the Restaurant row together, in one transaction
    Restaurant applyAsManager(Manager manager, Restaurant restaurant);

    Optional<Restaurant> findById(Long id);

    Optional<Restaurant> findByManagerId(Long managerId);

    List<Restaurant> findByStatus(RestaurantStatus status);

    void updateStatus(Long restaurantId, RestaurantStatus newStatus);

    // added for the hidden and displayed restaurants
    List<Restaurant> findOpenRestaurants();

    void setOpen(Long restaurantId, boolean open);

}