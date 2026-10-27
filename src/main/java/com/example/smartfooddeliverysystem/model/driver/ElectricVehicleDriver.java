package com.example.smartfooddeliverysystem.model.driver;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import java.time.Instant;

public final class ElectricVehicleDriver extends Driver {
    public ElectricVehicleDriver(Long id, String fullName, String phoneNumber, double latitude, double longitude, double averageSpeedKmh, DriverStatus status, boolean active, long version, Instant createdAt, Instant updatedAt, double baseLatitude, double baseLongitude, Double remainingRangeKm) {
        super(id, fullName, phoneNumber, latitude, longitude, averageSpeedKmh, VehicleType.ELECTRIC_VEHICLE, status, active, version, createdAt, updatedAt, baseLatitude, baseLongitude, remainingRangeKm);
    }
    @Override protected String tripRejectionReason(DeliveryRequirements trip,DriverTypeRules rules) {
        String reason=distanceLimits(trip,rules);
        if(reason!=null)return reason;
        if(getRemainingRangeKm()==null)return "Remaining EV range is unknown";
        return getRemainingRangeKm()>=trip.totalKm()?null:"Insufficient EV range";
    }
    @Override protected Double rangeAfterReservation(DeliveryRequirements trip){return Math.max(0,getRemainingRangeKm()-trip.totalKm());}
}
