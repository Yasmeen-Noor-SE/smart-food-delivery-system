package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.model.user.User;

public final class UserSession {

    private static User currentUser;

    private UserSession() {
    }

    public static void setCurrentUser(User user) {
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
    }
}