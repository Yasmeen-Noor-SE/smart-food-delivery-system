package com.example.smartfooddeliverysystem.service.dto;
import com.example.smartfooddeliverysystem.model.driver.*;
/** Admin-editable fields; id, version, timestamps and active flag are managed separately. */
public record DriverDetailsRequest(String fullName, String phoneNumber, double latitude,
        double longitude, double averageSpeedKmh, VehicleType vehicleType, DriverStatus status) { }
