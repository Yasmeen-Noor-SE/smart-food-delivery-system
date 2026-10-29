package com.example.smartfooddeliverysystem.service.dto;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.driver.*;

public record DriverDetailsRequest(String fullName, String phoneNumber, double latitude,
        double longitude, double averageSpeedKmh, VehicleType vehicleType, DriverStatus status,Double remainingRangeKm) {
    public DriverDetailsRequest(String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status){
        this(name,phone,lat,lng,speed,type,status,null);
    }
}
