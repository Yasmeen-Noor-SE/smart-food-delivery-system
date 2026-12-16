package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.user.Customer;
import org.mindrot.jbcrypt.BCrypt;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.UserRepository;

import java.util.Optional;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User login(String email, String password) {
        if (password == null || password.isEmpty()) throw new SecurityException("Invalid email or password");
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new SecurityException("Passwords longer than 72 UTF-8 bytes are not supported. If this is an existing password, contact the administrator.");
        Optional<User> userOpt;
        try {
            userOpt = userRepository.findByEmail(email == null ? "" : email.trim());
        } catch (IllegalStateException error) {
            throw new SecurityException(error.getMessage(), error);
        }

        if (userOpt.isEmpty()) {
            throw new SecurityException("Invalid email or password");
        }

        User user = userOpt.get();

        boolean passwordMatches = BCrypt.checkpw(password, user.getPasswordHash());
        if (!passwordMatches) {
            throw new SecurityException("Invalid email or password");
        }

        if (!user.isActive()) {
            throw new SecurityException("This account has been deactivated");
        }

        return user;
    }

    public User signUpCustomer(String email, String password, String fullName,
                               String phoneNumber, String defaultDeliveryAddress) {

        AuthService.validateAccount(email, password, fullName, phoneNumber);
        email = AuthService.validateEmail(email);
        fullName = AuthService.validateRequiredText(fullName, "Full name");
        phoneNumber = AuthService.validatePhone(phoneNumber);
        if (userRepository.findByEmail(email).isPresent()) {
            throw new SecurityException("An account with this email already exists");
        }

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        Customer newCustomer = new Customer(
                null,
                email,
                hashedPassword,
                fullName,
                phoneNumber,
                true,
                null,
                defaultDeliveryAddress
        );

        return userRepository.save(newCustomer);
    }
    public static String validateEmail(String value) {
        String email = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 255 || !hasEmailFormat(email))
            throw new IllegalArgumentException("Enter a valid email address.");
        return email;
    }

    private static boolean hasEmailFormat(String email) {
        int at = email.indexOf('@');

        int dot = email.lastIndexOf('.', email.length() - 2);
        if (at <= 0 || dot <= at + 1 || email.indexOf('@', at + 1) >= 0) {
            return false;
        }

        for (int i = 0; i < email.length(); i++) {
            char character = email.charAt(i);

            if (character == ' ' || (character >= '\t' && character <= '\r')) {
                return false;
            }
        }
        return true;
    }

    public static String validateRequiredText(String value, String name) {
        if (value == null || value.isBlank() || value.trim().length() > 255)
            throw new IllegalArgumentException(name + " is required and must be at most 255 characters.");
        return value.trim();
    }
    public static void validatePassword(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Enter a password.");
        if (value.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("Password must fit within 72 UTF-8 bytes.");
    }
    public static String validatePhone(String value) {
        String phone = value == null ? "" : value.trim();
        String digits = phone.replaceAll("[ ()-]", "");
        if (phone.length() > 30 || !digits.matches("\\+?[0-9]{7,15}"))
            throw new IllegalArgumentException("Enter a phone number with 7 to 15 digits, optionally starting with +.");
        return phone;
    }
    public static void validateAccount(String email, String password, String fullName, String phone) {
        validateEmail(email); validatePassword(password); validateRequiredText(fullName, "Full name"); validatePhone(phone);
    }
}
