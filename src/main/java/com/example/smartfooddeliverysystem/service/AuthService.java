package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.user.Customer;
import org.mindrot.jbcrypt.BCrypt;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.UserRepository;

import java.util.Optional;

public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User login(String email, String password) {
        if (password == null || password.isEmpty()) throw new AuthenticationException("Invalid email or password");
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new AuthenticationException("Passwords longer than 72 UTF-8 bytes are not supported. If this is an existing password, contact the administrator.");
        Optional<User> userOpt;
        try {
            userOpt = userRepository.findByEmail(email == null ? "" : email.trim());
        } catch (com.example.smartfooddeliverysystem.repository.exception.AccountLookupException error) {
            throw new AuthenticationException(error.getMessage());
        }

        if (userOpt.isEmpty()) {
            throw new AuthenticationException("Invalid email or password");
        }

        User user = userOpt.get();

        boolean passwordMatches = BCrypt.checkpw(password, user.getPasswordHash());
        if (!passwordMatches) {
            throw new AuthenticationException("Invalid email or password");
        }

        if (!user.isActive()) {
            throw new AuthenticationException("This account has been deactivated");
        }

        return user;
    }

    public User signUpCustomer(String email, String password, String fullName,
                               String phoneNumber, String defaultDeliveryAddress) {

        AccountValidation.account(email, password, fullName, phoneNumber);
        email = AccountValidation.email(email);
        fullName = AccountValidation.required(fullName, "Full name");
        phoneNumber = AccountValidation.phone(phoneNumber);
        if (userRepository.findByEmail(email).isPresent()) {
            throw new AuthenticationException("An account with this email already exists");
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
}
