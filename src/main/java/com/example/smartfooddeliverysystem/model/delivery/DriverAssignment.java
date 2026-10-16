package com.example.smartfooddeliverysystem.model.delivery;
import com.example.smartfooddeliverysystem.model.driver.Driver;
public record DriverAssignment(Long orderId,Driver driver,double assignedTripDistanceKm) {}
