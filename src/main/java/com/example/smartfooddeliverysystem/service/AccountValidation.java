package com.example.smartfooddeliverysystem.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AccountValidation {
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private AccountValidation() { }
    public static String email(String value) {
        String email = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 255 || !EMAIL.matcher(email).matches())
            throw new IllegalArgumentException("Enter a valid email address.");
        return email;
    }
    public static String required(String value, String name) {
        if (value == null || value.isBlank() || value.trim().length() > 255)
            throw new IllegalArgumentException(name + " is required and must be at most 255 characters.");
        return value.trim();
    }
    public static void password(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Enter a password.");
        if (value.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("Password must fit within 72 UTF-8 bytes.");
    }
    public static String phone(String value) {
        String phone = value == null ? "" : value.trim();
        String digits = phone.replaceAll("[ ()-]", "");
        if (phone.length() > 30 || !digits.matches("\\+?[0-9]{7,15}"))
            throw new IllegalArgumentException("Enter a phone number with 7 to 15 digits, optionally starting with +.");
        return phone;
    }
    public static void account(String email, String password, String fullName, String phone) {
        email(email); password(password); required(fullName, "Full name"); phone(phone);
    }
}
