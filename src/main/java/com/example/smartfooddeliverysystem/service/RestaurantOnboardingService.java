package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.user.User;
import org.mindrot.jbcrypt.BCrypt;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Manager;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class RestaurantOnboardingService {

    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;

    public RestaurantOnboardingService(RestaurantRepository restaurantRepository, UserRepository userRepository) {
        this.restaurantRepository = restaurantRepository;
        this.userRepository = userRepository;
    }

    public Restaurant applyAsManager(String email, String password, String fullName, String phoneNumber,
                                     String restaurantName, String street, String city,
                                     double latitude, double longitude, String proofUrl) {

        if (userRepository.findByEmail(email).isPresent()) {
            throw new AuthenticationException("An account with this email already exists");
        }

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        Manager newManager = new Manager(
                null, email, hashedPassword, fullName, phoneNumber,
                true, null, null // restaurantId unknown yet — filled in by the DB transaction
        );

        Restaurant newRestaurant = new Restaurant(
                null, null, restaurantName, street, city, latitude, longitude,
                RestaurantStatus.PENDING, proofUrl, null, false,
                5.0, new BigDecimal("10.00"), null
        );

        return restaurantRepository.applyAsManager(newManager, newRestaurant);
    }

    public void approveApplication(Long restaurantId) {
        restaurantRepository.updateStatus(restaurantId, RestaurantStatus.APPROVED);
    }

    public void rejectApplication(Long restaurantId) {
        restaurantRepository.updateStatus(restaurantId, RestaurantStatus.REJECTED);
    }

    // add to RestaurantOnboardingService
    public List<Restaurant> getPendingApplications() {
        return restaurantRepository.findByStatus(RestaurantStatus.PENDING);
    }

    public Optional<User> getManagerForRestaurant(Restaurant restaurant) {
        return userRepository.findById(restaurant.getManagerId());
    }

    public Optional<Restaurant> getRestaurantForManager(Long managerId) {
        return restaurantRepository.findByManagerId(managerId);
    }

    public void setRestaurantOpen(Long restaurantId, boolean open) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));

        if (restaurant.getStatus() != RestaurantStatus.APPROVED) {
            throw new IllegalStateException("Cannot change open status until the restaurant is approved");
        }

        restaurantRepository.setOpen(restaurantId, open);
    }
}