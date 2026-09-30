package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.CartService;

public final class UserSession {

    private static User currentUser;

    private UserSession() {
    }

    public static void setCurrentUser(User user) {
        // clear active cart when a new user logs in to prevent cart contamination
        if (currentUser != null && !currentUser.equals(user)) {
            CartService.getInstance().clearCart();
        }
        currentUser = user;
    }

    public static User getCurrentUser() {
        if (currentUser == null) {
            throw new IllegalStateException("No user is logged in");
        }
        return currentUser;
    }

    public static void clear() {

        currentUser = null;
        CartService.getInstance().clearCart();
    }
}