package com.example.smartfooddeliverysystem.model.restaurant;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Restaurant {

    private Long id;
    private Long managerId;
    private String name;
    private String street;
    private String city;
    private double latitude;
    private double longitude;
    private RestaurantStatus status;
    private String proofUrl;
    private String iconUrl;
    private boolean open;
    private double deliveryZoneRadiusKm;
    private BigDecimal minimumOrderValue;
    private LocalDateTime createdAt;

    public Restaurant(Long id, Long managerId, String name, String street, String city,
                      double latitude, double longitude, RestaurantStatus status,
                      String proofUrl, String iconUrl, boolean open,
                      double deliveryZoneRadiusKm, BigDecimal minimumOrderValue,
                      LocalDateTime createdAt) {
        this.id = id;
        this.managerId = managerId;
        this.name = name;
        this.street = street;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
        this.proofUrl = proofUrl;
        this.iconUrl = iconUrl;
        this.open = open;
        this.deliveryZoneRadiusKm = deliveryZoneRadiusKm;
        this.minimumOrderValue = minimumOrderValue;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getManagerId() {
        return managerId;
    }

    public String getName() {
        return name;
    }

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public RestaurantStatus getStatus() {
        return status;
    }

    public String getProofUrl() {
        return proofUrl;
    }

    public String getIconUrl() {
        return iconUrl;
    }

    public boolean isOpen() {
        return open;
    }

    public double getDeliveryZoneRadiusKm() {
        return deliveryZoneRadiusKm;
    }

    public BigDecimal getMinimumOrderValue() {
        return minimumOrderValue;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}