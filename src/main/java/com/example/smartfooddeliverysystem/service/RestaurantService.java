package com.example.smartfooddeliverysystem.service;
import java.io.UncheckedIOException;
import com.example.smartfooddeliverysystem.model.user.User.Role;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import org.mindrot.jbcrypt.BCrypt;
import java.io.*;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class RestaurantService {
    public static final long MAX_PROOF_BYTES = 10L * 1024 * 1024;
    private static final Logger LOG=Logger.getLogger(RestaurantService.class.getName());
    private final RestaurantRepository restaurantRepository;
    private final UserRepository userRepository;
    public RestaurantService(RestaurantRepository restaurants) { this(restaurants,new UserRepository()); }
    public RestaurantService(RestaurantRepository restaurants,UserRepository users) {
        this.restaurantRepository=restaurants;
        this.userRepository=users;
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
        validateApplication(email, password, fullName, phone, name, street, city, latitude, longitude);
        RestaurantService.validateProof(proof);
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
    public static void validateProof(File file) {
        if (file == null || !file.isFile() || !file.canRead()) throw new IllegalArgumentException("Choose a readable business proof document.");
        if (file.length() == 0 || file.length() > MAX_PROOF_BYTES) throw new IllegalArgumentException("Business proof must be non-empty and no larger than 10 MB.");
        String name = file.getName().toLowerCase(java.util.Locale.ROOT);
        try {
            if (name.endsWith(".pdf")) {
                try (InputStream input = Files.newInputStream(file.toPath())) {
                    if (!java.util.Arrays.equals(input.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                        throw new IllegalArgumentException("The selected file is not a PDF document.");
                }
            } else if (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")) {
                try (var input = ImageIO.createImageInputStream(file)) {
                    var readers = ImageIO.getImageReaders(input);
                    if (!readers.hasNext()) throw new IllegalArgumentException("The selected file is not a supported image.");
                    var reader = readers.next();
                    try {
                        reader.setInput(input);
                        String format = reader.getFormatName();
                        boolean expected = name.endsWith(".png") ? format.equalsIgnoreCase("png") : format.equalsIgnoreCase("jpeg") || format.equalsIgnoreCase("jpg");
                        if (!expected || reader.getWidth(0) <= 0 || reader.getHeight(0) <= 0 || (long)reader.getWidth(0) * reader.getHeight(0) > 40_000_000)
                            throw new IllegalArgumentException("Choose a valid PNG or JPEG image up to 40 megapixels.");
                    } finally { reader.dispose(); }
                }
            } else throw new IllegalArgumentException("Choose a PDF, PNG or JPEG document.");
        } catch (IOException e) { throw new IllegalArgumentException("Could not read the proof document. Choose another file.", e); }
    }
}
