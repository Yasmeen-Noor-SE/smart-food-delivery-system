package com.example.smartfooddeliverysystem.service.exception;

public class RestaurantUnavailableException extends IllegalStateException {
    public RestaurantUnavailableException(String message) { super(message); }
}
