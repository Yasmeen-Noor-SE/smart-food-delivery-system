package com.example.smartfooddeliverysystem.presentation;
import com.example.smartfooddeliverysystem.model.Cart;

import com.example.smartfooddeliverysystem.model.user.User;

import java.util.Optional;


public final class UserSession {

    private static UserSession instance;
    private volatile User currentUser;
    private final Cart cart = new Cart();

    public Cart getCart() {
        return cart;
    }

    private UserSession() { }

    public static synchronized UserSession getInstance() {
        if (instance == null) instance = new UserSession();
        return instance;
    }

    public void setCurrentUser(User user) {
        
        if (currentUser != null && !currentUser.equals(user)) {
            cart.clear();
        }
        currentUser = user;
    }

    public Optional<User> findCurrentUser() {
        return Optional.ofNullable(currentUser);
    }

    public boolean isCurrentUser(User user) {
        return user != null && currentUser == user;
    }

    public void clear() {

        currentUser = null;
        cart.clear();
    }
}
