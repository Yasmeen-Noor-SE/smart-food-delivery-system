package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import java.io.*;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class RestaurantService {
    public static final long MAX_PROOF_BYTES = 10L * 1024 * 1024;
    private static final Logger LOG=Logger.getLogger(RestaurantService.class.getName());
    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    private final RestaurantApplicationService applications;
    public RestaurantService(RestaurantRepository restaurants) { this(restaurants,new UserRepository()); }
    public RestaurantService(RestaurantRepository restaurants,UserRepository users) {
        this(restaurants, users, new RestaurantApplicationService(restaurants, users));
    }
    public RestaurantService(RestaurantRepository restaurants, UserRepository users,
                             RestaurantApplicationService applications) {
        this.restaurantRepository = java.util.Objects.requireNonNull(restaurants);
        this.userRepository = java.util.Objects.requireNonNull(users);
        this.applications = java.util.Objects.requireNonNull(applications);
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
    public Restaurant applyAsManager(String email, String password, String fullName, String phoneNumber,
                                     String restaurantName, String street, String city,
                                     double latitude, double longitude, String proofUrl) {
        return applications.applyAsManager(email,password,fullName,phoneNumber,restaurantName,street,city,latitude,longitude,proofUrl);
    }

    public void validateApplication(String email, String password, String fullName, String phoneNumber,
                                    String restaurantName, String street, String city, double latitude, double longitude) {
        applications.validateApplication(email,password,fullName,phoneNumber,restaurantName,street,city,latitude,longitude);
    }

    public boolean proofIsInUse(String email, String proofUrl) {
        return applications.proofIsInUse(email,proofUrl);
    }

    public void approveApplication(Long restaurantId) {
        applications.approveApplication(restaurantId);
    }

    public void rejectApplication(Long restaurantId) {
        applications.rejectApplication(restaurantId);
    }

    public List<Restaurant> getPendingApplications() {
        return applications.getPendingApplications();
    }

    public Optional<User> getManagerForRestaurant(Restaurant restaurant) {
        return userRepository.findById(restaurant.getManagerId());
    }

    public Optional<Restaurant> getRestaurantForManager(Long managerId) {
        return restaurantRepository.findByManagerId(managerId);
    }

    public void setRestaurantOpen(User manager, Long restaurantId, boolean open) {
        if (manager == null || manager.getId() == null || manager.getId() <= 0
                || !manager.isActive() || manager.getRole() != Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required");
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));

        if (!manager.getId().equals(restaurant.getManagerId()))
            throw new IllegalArgumentException("You cannot change another restaurant's open status");
        if (restaurant.getStatus() != RestaurantStatus.APPROVED) {
            throw new IllegalStateException("Cannot change open status until the restaurant is approved");
        }

        restaurantRepository.setOpen(restaurantId, open);
    }
    public Restaurant application(User manager) {
        if (manager == null || manager.getId() == null || !manager.isActive() || manager.getRole() != Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required.");
        return restaurantRepository.findByManagerId(manager.getId()).orElseThrow(() -> new IllegalStateException("No restaurant application is linked to this account."));
    }
    public Restaurant approved(User manager) {
        Restaurant restaurant = application(manager);
        if (restaurant.getStatus() != RestaurantStatus.APPROVED)
            throw new IllegalStateException("Your restaurant must be approved before using the manager workspace.");
        return restaurant;
    }
    public Restaurant apply(String email, String password, String fullName, String phone, String name,
                            String street, String city, double latitude, double longitude, File proof, FileStorageService storage) {
        return applications.apply(email,password,fullName,phone,name,street,city,latitude,longitude,proof,storage);
    }
    public static void validateProof(File file) { BusinessProofValidator.validate(file); }
}
