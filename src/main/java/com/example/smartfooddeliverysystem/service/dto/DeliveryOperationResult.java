package com.example.smartfooddeliverysystem.service.dto;
/** The primary change committed successfully even if subsequent queue processing failed. */
public record DeliveryOperationResult<T>(T value, String warning) { }
