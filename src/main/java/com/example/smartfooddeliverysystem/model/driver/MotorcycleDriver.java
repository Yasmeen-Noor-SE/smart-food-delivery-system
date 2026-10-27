package com.example.smartfooddeliverysystem.model.driver;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import java.time.Instant;

public final class MotorcycleDriver extends Driver {
    public MotorcycleDriver(Long id, String fullName, String phoneNumber, double latitude, double longitude, double averageSpeedKmh, DriverStatus status, boolean active, long version, Instant createdAt, Instant updatedAt, double baseLatitude, double baseLongitude, Double remainingRangeKm) {
        super(id, fullName, phoneNumber, latitude, longitude, averageSpeedKmh, VehicleType.MOTORCYCLE, status, active, version, createdAt, updatedAt, baseLatitude, baseLongitude, remainingRangeKm);
    }
    @Override protected String tripRejectionReason(DeliveryRequirements trip,DriverTypeRules rules) {
        return distanceLimits(trip,rules);
    }
}
