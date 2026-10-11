package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class Order {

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
    private LocalDateTime createdAt;
    private List<OrderItem> items;

    public Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 BigDecimal totalAmount, LocalDateTime createdAt, List<OrderItem> items) {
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

    public Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 BigDecimal totalAmount, LocalDateTime createdAt, List<OrderItem> items, Long driverId) {
        this(id,customerId,restaurantId,status,deliveryAddress,deliveryLatitude,deliveryLongitude,totalAmount,createdAt,items);
        this.driverId = driverId;
    }
    public Long getDriverId() { return driverId; }

    public Order(Long id, Long customerId, Long restaurantId, OrderStatus status,
                 String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                 OrderPriceBreakdown pricing, LocalDateTime createdAt, List<OrderItem> items, Long driverId) {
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
