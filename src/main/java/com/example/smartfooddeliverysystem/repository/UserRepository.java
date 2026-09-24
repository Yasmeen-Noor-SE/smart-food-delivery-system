package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.user.User;

import java.util.Optional;

public interface UserRepository {

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    User save(User user);

}