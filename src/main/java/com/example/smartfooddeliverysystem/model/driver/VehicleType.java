package com.example.smartfooddeliverysystem.model.driver;

public enum VehicleType {
    BICYCLE("Bicycle"), MOTORCYCLE("Motorcycle"), CAR("Car"), ELECTRIC_VEHICLE("Electric Vehicle");
    private final String displayName;
    VehicleType(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
}
