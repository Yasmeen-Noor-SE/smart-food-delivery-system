package com.example.smartfooddeliverysystem.model.driver;

import java.time.LocalDateTime;

/** Immutable driver snapshot. Busy status is controlled by delivery assignment, never admin edits. */
public final class Driver {
    private final double baseLatitude;
    private final double baseLongitude;
    private final Long id;
    private final String fullName;
    private final String phoneNumber;
    private final double latitude;
    private final double longitude;
    private final double averageSpeedKmh;
    private final VehicleType vehicleType;
    private final DriverStatus status;
    private final boolean active;
    private final long version;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public Driver(Long id, String fullName, String phoneNumber, double latitude, double longitude,
                  double averageSpeedKmh, VehicleType vehicleType, DriverStatus status,
                  boolean active, long version, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id,fullName,phoneNumber,latitude,longitude,averageSpeedKmh,vehicleType,status,active,version,createdAt,updatedAt,latitude,longitude);
    }
    public Driver(Long id, String fullName, String phoneNumber, double latitude, double longitude,
                  double averageSpeedKmh, VehicleType vehicleType, DriverStatus status,
                  boolean active, long version, LocalDateTime createdAt, LocalDateTime updatedAt,
                  double baseLatitude, double baseLongitude) {
        this.baseLatitude=baseLatitude; this.baseLongitude=baseLongitude;
        this.id = id; this.fullName = fullName; this.phoneNumber = phoneNumber;
        this.latitude = latitude; this.longitude = longitude; this.averageSpeedKmh = averageSpeedKmh;
        this.vehicleType = vehicleType; this.status = status; this.active = active;
        this.version = version; this.createdAt = createdAt; this.updatedAt = updatedAt;
    }
    public double getBaseLatitude() { return baseLatitude; }
    public double getBaseLongitude() { return baseLongitude; }
    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getPhoneNumber() { return phoneNumber; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public double getAverageSpeedKmh() { return averageSpeedKmh; }
    public VehicleType getVehicleType() { return vehicleType; }
    public DriverStatus getStatus() { return status; }
    public boolean isActive() { return active; }
    public boolean isAvailable() { return active && status == DriverStatus.AVAILABLE; }
    public long getVersion() { return version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
