package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;

import java.util.List;
import java.util.stream.Collectors;

public class RestaurantCatalogService {
    private final RestaurantRepository restaurantRepository;
    public RestaurantCatalogService(RestaurantRepository restaurantRepository) {
        this.restaurantRepository = restaurantRepository;
    }


    public List<Restaurant> getAvailableRestaurants() {
        return restaurantRepository.findOpenRestaurants();
    }


    public List<Restaurant> searchAvailableRestaurants(String query) {
        if (query == null || query.isBlank()) {
            return getAvailableRestaurants();
        }
        String lowerQuery = query.toLowerCase().trim();
        return getAvailableRestaurants().stream()
                .filter(r -> r.getName() != null && r.getName().toLowerCase().contains(lowerQuery))
                .collect(Collectors.toList());
    }
}
