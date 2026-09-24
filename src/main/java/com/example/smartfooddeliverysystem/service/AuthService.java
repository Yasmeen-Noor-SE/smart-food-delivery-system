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
        Optional<User> userOpt = userRepository.findByEmail(email);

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

        if (userRepository.findByEmail(email).isPresent()) {
            throw new AuthenticationException("An account with this email already exists");
        }

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        Customer newCustomer = new Customer(
                null,               // id — not assigned yet, DB generates it
                email,
                hashedPassword,
                fullName,
                phoneNumber,
                true,               // active by default
                null,               // createdAt — DB generates it (DEFAULT NOW())
                defaultDeliveryAddress
        );

        return userRepository.save(newCustomer);
    }
}