package com.example.smartfooddeliverysystem.presentation;
import com.example.smartfooddeliverysystem.model.Cart;

import com.example.smartfooddeliverysystem.model.user.User;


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

    public User getCurrentUser() {
        if (currentUser == null) {
            throw new IllegalStateException("No user is logged in");
        }
        return currentUser;
    }

    public void clear() {

        currentUser = null;
        cart.clear();
    }
}
