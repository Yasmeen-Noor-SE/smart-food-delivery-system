package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.VehicleType;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.delivery.GeoDistance;

public class DriverPolicyValidator {
    private static final double BICYCLE_MAX_DELIVERY_DISTANCE_KM = 4.0;
    private static final double BICYCLE_MAX_TOTAL_DISTANCE_KM = 6.0;

    private static final double MOTORCYCLE_MAX_DELIVERY_DISTANCE_KM = 12.0;
    private static final double MOTORCYCLE_MAX_TOTAL_DISTANCE_KM = 18.0;

    private DriverPolicyValidator() { }

    public static void validateAssignment(Driver driver, Order order, double driverLat, double driverLng, double restaurantLat, double restaurantLng) {
        if (driver == null || order == null) {
            throw new IllegalArgumentException("Driver and Order are required for policy validation");
        }

        VehicleType vehicleType = driver.getVehicleType();
        Double deliveryDistance = order.getDeliveryDistanceKm();

        if (vehicleType == VehicleType.BICYCLE) {
            // 1. Check strict delivery distance limit first
            if (deliveryDistance != null && deliveryDistance > BICYCLE_MAX_DELIVERY_DISTANCE_KM) {
                throw new IllegalArgumentException("Bicycle drivers cannot handle delivery legs exceeding " + BICYCLE_MAX_DELIVERY_DISTANCE_KM + " km.");
            }

            // 2. Calculate total trip effort (Driver -> Restaurant -> Customer)
            double driverToRestaurant = GeoDistance.kilometers(driverLat, driverLng, restaurantLat, restaurantLng);
            double totalDistance = driverToRestaurant + (deliveryDistance != null ? deliveryDistance : 0.0);

            if (totalDistance > BICYCLE_MAX_TOTAL_DISTANCE_KM) {
                throw new IllegalArgumentException(
                        String.format("Bicycle courier ineligible: total trip distance (%.2f km) exceeds the %.1f km fatigue limit.",
                                totalDistance, BICYCLE_MAX_TOTAL_DISTANCE_KM)
                );
            }
        }
        else if (vehicleType == VehicleType.MOTORCYCLE) {
            if (deliveryDistance != null && deliveryDistance > MOTORCYCLE_MAX_DELIVERY_DISTANCE_KM) {
                throw new IllegalArgumentException("Motorcycle drivers cannot handle delivery legs exceeding " + MOTORCYCLE_MAX_DELIVERY_DISTANCE_KM + " km.");
            }

            double driverToRestaurant = GeoDistance.kilometers(driverLat, driverLng, restaurantLat, restaurantLng);
            double totalDistance = driverToRestaurant + (deliveryDistance != null ? deliveryDistance : 0.0);

            if (totalDistance > MOTORCYCLE_MAX_TOTAL_DISTANCE_KM) {
                throw new IllegalArgumentException(
                        String.format("Motorcycle courier ineligible: total trip distance (%.2f km) exceeds the %.1f km range limit.",
                                totalDistance, MOTORCYCLE_MAX_TOTAL_DISTANCE_KM)
                );
            }
        }
    }
}

