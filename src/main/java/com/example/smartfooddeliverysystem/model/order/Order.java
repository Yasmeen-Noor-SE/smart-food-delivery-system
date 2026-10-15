package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public abstract class Order {

    private java.time.Instant confirmationOpenAt;
    private java.time.Instant scheduledFor;
    private java.time.Instant preparationReleaseAt;
    private Double assignedTripDistanceKm;
    public abstract OrderType getType();
    public java.time.Instant getConfirmationOpenAt() { return confirmationOpenAt; }
    public boolean isConfirmationOpen(Instant now) { java.util.Objects.requireNonNull(now); return true; }
    public boolean isManagerActionOpen(Instant now) {
        return status.hasManagerAction() && (status == OrderStatus.PENDING ? isConfirmationOpen(now) : isReleased(now));
    }
    protected void setConfirmationOpenAt(Instant opening) {
        if (opening == null || !opening.isBefore(preparationReleaseAt)) throw new IllegalArgumentException("Confirmation must open before preparation");
        confirmationOpenAt = opening;
    }
    public boolean isReleased(java.time.Instant now) { java.util.Objects.requireNonNull(now); return true; }
    public void validatePlacement(java.time.Instant now) { java.util.Objects.requireNonNull(now); }
    public java.time.Instant getScheduledFor() { return scheduledFor; }
    public java.time.Instant getPreparationReleaseAt() { return preparationReleaseAt; }
    public Double getAssignedTripDistanceKm() { return assignedTripDistanceKm; }
    protected void setSchedule(java.time.Instant target,java.time.Instant release) {
        if(target==null || release==null || !release.isBefore(target)) throw new IllegalArgumentException("Invalid scheduled times");
        scheduledFor=target;preparationReleaseAt=release;
    }
    void restoreTripDistance(Double distance) {
        if(distance!=null && (!Double.isFinite(distance) || distance<0)) throw new IllegalArgumentException("Invalid assigned distance");
        assignedTripDistanceKm=distance;
    }
    private Long driverId;
    private Long id;
    private Long customerId;
    private Long restaurantId;
    private OrderStatus status;
    private String deliveryAddress;
    private double deliveryLatitude;
    private double deliveryLongitude;
    private BigDecimal totalAmount;
    private OrderPriceBreakdown pricing;
    private Instant createdAt;
    private List<OrderItem> items;

    protected Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 BigDecimal totalAmount, Instant createdAt, List<OrderItem> items) {
        this.id = id;
        this.customerId = customerId;
        this.restaurantId = restaurantId;
        this.status = status;
        this.deliveryAddress = deliveryAddress;
        this.deliveryLatitude = deliveryLatitude;
        this.deliveryLongitude = deliveryLongitude;
        this.totalAmount = totalAmount;
        this.pricing = new OrderPriceBreakdown(totalAmount, BigDecimal.ZERO, null);
        this.createdAt = createdAt;
        this.items = List.copyOf(items);
    }

    protected Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 BigDecimal totalAmount, Instant createdAt, List<OrderItem> items, Long driverId) {
        this(id,customerId,restaurantId,status,deliveryAddress,deliveryLatitude,deliveryLongitude,totalAmount,createdAt,items);
        this.driverId = driverId;
    }
    public Long getDriverId() { return driverId; }

    protected Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 OrderPriceBreakdown pricing, Instant createdAt, List<OrderItem> items, Long driverId) {
        this(id, customerId, restaurantId, status, deliveryAddress, deliveryLatitude, deliveryLongitude,
                pricing.totalAmount(), createdAt, items, driverId);
        this.pricing = pricing;
    }

    public OrderPriceBreakdown getPricing() { return pricing; }
    public BigDecimal getFoodSubtotal() { return pricing.foodSubtotal(); }
    public BigDecimal getDeliveryFee() { return pricing.deliveryFee(); }
    public Double getDeliveryDistanceKm() { return pricing.distanceKm(); }

    public Long getId() {
        return id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Long getRestaurantId() {
        return restaurantId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public boolean canRecordPickup() { return status == OrderStatus.READY && driverId != null; }
    public boolean canRecordDelivery() { return status == OrderStatus.OUT_FOR_DELIVERY && driverId != null; }

    public boolean canConfirm() {
        return status == OrderStatus.PENDING;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public double getDeliveryLatitude() {
        return deliveryLatitude;
    }

    public double getDeliveryLongitude() {
        return deliveryLongitude;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
