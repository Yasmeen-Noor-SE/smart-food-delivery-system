package com.example.smartfooddeliverysystem.model.driver;
import java.time.Instant;
public record DriverSnapshot(Long id,String fullName,String phoneNumber,double latitude,double longitude,double averageSpeedKmh,
        VehicleType vehicleType,DriverStatus status,boolean active,long version,Instant createdAt,Instant updatedAt,
        double baseLatitude,double baseLongitude,Double remainingRangeKm) {
    public DriverSnapshot {
        java.util.Objects.requireNonNull(vehicleType);java.util.Objects.requireNonNull(status);
        if(remainingRangeKm!=null && (!Double.isFinite(remainingRangeKm) || remainingRangeKm<0)) throw new IllegalArgumentException("Invalid remaining range");
        if(vehicleType!=VehicleType.ELECTRIC_VEHICLE && remainingRangeKm!=null) throw new IllegalArgumentException("Only electric vehicles have remaining range");
    }
}
