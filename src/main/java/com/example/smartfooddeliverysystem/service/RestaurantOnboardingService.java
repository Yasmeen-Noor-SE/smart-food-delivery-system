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

        validateApplication(email, password, fullName, phoneNumber, restaurantName, street, city, latitude, longitude);
        email = AccountValidation.email(email);
        fullName = AccountValidation.required(fullName, "Full name");
        phoneNumber = AccountValidation.phone(phoneNumber);
        restaurantName = AccountValidation.required(restaurantName, "Restaurant name");
        street = AccountValidation.required(street, "Street address");
        city = AccountValidation.required(city, "City");
        if (proofUrl == null || proofUrl.isBlank()) throw new IllegalArgumentException("A business proof document is required.");

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        Manager newManager = new Manager(
                null, email, hashedPassword, fullName, phoneNumber,
                true, null, null
        );

        Restaurant newRestaurant = new Restaurant(
                null, null, restaurantName, street, city, latitude, longitude,
                RestaurantStatus.PENDING, proofUrl, null, false,
                5.0, new BigDecimal("10.00"), null
        );

        return restaurantRepository.applyAsManager(newManager, newRestaurant);
    }

    public void validateApplication(String email, String password, String fullName, String phoneNumber,
                                    String restaurantName, String street, String city, double latitude, double longitude) {
        AccountValidation.account(email, password, fullName, phoneNumber);
        AccountValidation.required(restaurantName, "Restaurant name");
        AccountValidation.required(street, "Street address");
        AccountValidation.required(city, "City");
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            throw new IllegalArgumentException("Choose a valid restaurant location.");
        if (userRepository.findByEmail(AccountValidation.email(email)).isPresent())
            throw new AuthenticationException("An account with this email already exists");
    }

    public boolean proofIsInUse(String email, String proofUrl) {
        return userRepository.findByEmail(AccountValidation.email(email))
                .flatMap(user -> restaurantRepository.findByManagerId(user.getId()))
                .map(restaurant -> java.util.Objects.equals(proofUrl, restaurant.getProofUrl())).orElse(false);
    }

    public void approveApplication(Long restaurantId) {
        restaurantRepository.updateStatus(restaurantId, RestaurantStatus.APPROVED);
    }

    public void rejectApplication(Long restaurantId) {
        restaurantRepository.updateStatus(restaurantId, RestaurantStatus.REJECTED);
    }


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
