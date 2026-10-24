package com.example.smartfooddeliverysystem.repository.exception;

public class OrderPlacementConflictException extends RuntimeException {
    public OrderPlacementConflictException(String message) { super(message); }
}
