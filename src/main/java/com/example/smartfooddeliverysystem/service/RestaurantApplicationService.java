package com.example.smartfooddeliverysystem.service;
import java.io.UncheckedIOException;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import org.mindrot.jbcrypt.BCrypt;
import java.io.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

public class RestaurantApplicationService {
    private static final Logger LOG=Logger.getLogger(RestaurantApplicationService.class.getName());
    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    public RestaurantApplicationService(RestaurantRepository restaurants,UserRepository users) {this.restaurantRepository=restaurants;this.userRepository=users;}
    public Restaurant applyAsManager(String email, String password, String fullName, String phoneNumber,
                                     String restaurantName, String street, String city,
                                     double latitude, double longitude, String proofUrl) {

        validateApplication(email, password, fullName, phoneNumber, restaurantName, street, city, latitude, longitude);
        email = AuthService.validateEmail(email);
        fullName = AuthService.validateRequiredText(fullName, "Full name");
        phoneNumber = AuthService.validatePhone(phoneNumber);
        restaurantName = AuthService.validateRequiredText(restaurantName, "Restaurant name");
        street = AuthService.validateRequiredText(street, "Street address");
        city = AuthService.validateRequiredText(city, "City");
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
        AuthService.validateAccount(email, password, fullName, phoneNumber);
        AuthService.validateRequiredText(restaurantName, "Restaurant name");
        AuthService.validateRequiredText(street, "Street address");
        AuthService.validateRequiredText(city, "City");
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            throw new IllegalArgumentException("Choose a valid restaurant location.");
        if (userRepository.findByEmail(AuthService.validateEmail(email)).isPresent())
            throw new SecurityException("An account with this email already exists");
    }
    public boolean proofIsInUse(String email, String proofUrl) {
        return userRepository.findByEmail(AuthService.validateEmail(email))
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
    public Restaurant apply(String email, String password, String fullName, String phone, String name,
                            String street, String city, double latitude, double longitude, File proof, FileStorageService storage) {
        validateApplication(email, password, fullName, phone, name, street, city, latitude, longitude);
        BusinessProofValidator.validate(proof);
        String filename = proof.getName();
        String suffix = filename.substring(filename.lastIndexOf('.')).toLowerCase(java.util.Locale.ROOT);
        String url;
        try { url = storage.uploadFile(proof, "proofs/" + UUID.randomUUID() + suffix); }
        catch (UncheckedIOException e) { throw e; }
        catch (RuntimeException e) { throw new UncheckedIOException("Could not upload your proof. Your entries have been kept; please retry.", new java.io.IOException(e)); }
        try { return applyAsManager(email, password, fullName, phone, name, street, city, latitude, longitude, url); }
        catch (RuntimeException failure) {
            try { if (!proofIsInUse(email,url) && !storage.deleteFile(url)) LOG.warning("An unused proof could not be removed after application submission failed."); }
            catch (RuntimeException cleanup) { LOG.warning("Proof cleanup failed after an unsuccessful application submission."); }
            throw failure;
        }
    }
}
