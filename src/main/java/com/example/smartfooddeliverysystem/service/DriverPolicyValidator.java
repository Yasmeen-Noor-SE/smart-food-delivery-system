package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.VehicleType;
import com.example.smartfooddeliverysystem.model.order.Order;

public class DriverPolicyValidator {
    private static final double BICYCLE_MAX_DISTANCE_KM = 4.0;

    private DriverPolicyValidator() { }
    public static void validateAssignment(Driver driver, Order order) {
        if (driver == null || order == null) {
            throw new IllegalArgumentException("Driver and Order are required for policy validation");
        }

        VehicleType vehicleType = driver.getVehicleType();
        Double distanceKm = order.getDeliveryDistanceKm();

        if (distanceKm != null && vehicleType == VehicleType.BICYCLE && distanceKm > BICYCLE_MAX_DISTANCE_KM) {
            throw new IllegalArgumentException("Bicycle drivers cannot be assigned to deliveries exceeding " + BICYCLE_MAX_DISTANCE_KM + " km.");
        }
    }
}

