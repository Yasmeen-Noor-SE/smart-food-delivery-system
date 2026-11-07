package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A customer's order with its items, delivery details, pricing, and current status.
 * Scheduled orders also have separate times for confirmation and preparation.
 */
public abstract class Order {
    public enum OrderType { STANDARD, EXPRESS, SCHEDULED }

    public enum OrderStatus {
        PENDING("Pending"), CONFIRMED("Confirmed"), PREPARING("Preparing"), READY("Ready"),
        OUT_FOR_DELIVERY("Out for Delivery"), DELIVERED("Delivered"), CANCELLED("Cancelled");

        private final String displayName;
        OrderStatus(String displayName) { this.displayName = displayName; }
        public String getDisplayName() { return displayName; }

        public OrderStatus nextLifecycleStatus() {
            switch (this) {
                case PENDING: return CONFIRMED;
                case CONFIRMED: return PREPARING;
                case PREPARING: return READY;
                case READY: return OUT_FOR_DELIVERY;
                case OUT_FOR_DELIVERY: return DELIVERED;
                default: throw new IllegalStateException(displayName + " orders cannot be modified");
            }
        }

        /**
         * Checks whether the order can move to the requested status.
         * Orders move one step at a time, and only pending orders can be cancelled.
         *
         * @param next the requested status
         * @return whether the transition is allowed
         */
        public boolean canTransitionTo(OrderStatus next) {
            if (next == null || isTerminal()) return false;
            return next == nextLifecycleStatus() || (this == PENDING && next == CANCELLED);
        }

        public boolean isTerminal() { return this == DELIVERED || this == CANCELLED; }

        public OrderStatus nextManagerStatus() {
            if (!hasManagerAction()) throw new IllegalStateException("No restaurant action is available for " + displayName);
            return nextLifecycleStatus();
        }
        public boolean hasManagerAction() {
            return this == PENDING || this == CONFIRMED || this == PREPARING;
        }
    }


    private java.time.Instant confirmationOpenAt;
    private java.time.Instant scheduledFor;
    private java.time.Instant preparationReleaseAt;
    private Double assignedTripDistanceKm;
    public abstract OrderType getType();
    public java.time.Instant getConfirmationOpenAt() { return confirmationOpenAt; }
    public boolean isConfirmationOpen(Instant now) { java.util.Objects.requireNonNull(now); return true; }
    /**
     * Checks whether the restaurant can take its next action at the given time.
     * Pending orders wait for confirmation to open. Later restaurant actions
     * wait until the order is released for preparation.
     *
     * @param now the time to check
     * @return whether the restaurant can act now
     */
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
    /**
     * @return the recorded distance for the assigned trip in kilometers, or
     *         {@code null} if no trip distance has been recorded
     */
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
    /**
     * @return the delivery distance used for pricing in kilometers, or
     *         {@code null} if no pricing distance has been recorded
     */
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

    /**
     * @return an unmodifiable list of the items in the order
     */
    public List<OrderItem> getItems() {
        return items;
    }
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            BigDecimal total,Instant created,List<OrderItem> items) {
        return create(id,customer,restaurant,status,address,lat,lng,total,created,items,null);
    }
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            BigDecimal total,Instant created,List<OrderItem> items,Long driver) {
        return create(id,customer,restaurant,status,address,lat,lng,new OrderPriceBreakdown(total,BigDecimal.ZERO,null),created,items,driver);
    }
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver) {
        return restore(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,
            pricing.deliveryType()==OrderType.EXPRESS?OrderType.EXPRESS:OrderType.STANDARD,null,null,null);
    }
    public static Order restore(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,OrderType type,Instant scheduled,Instant release,Double trip) {
        return restore(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,type,scheduled,release,trip,
            type == OrderType.SCHEDULED && release != null ? release.minusSeconds(90 * 60) : null);
    }
    public static Order restore(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,OrderType type,Instant scheduled,Instant release,Double trip,Instant confirmation) {
        java.util.Objects.requireNonNull(type,"Order type is required");
        if(type!=OrderType.SCHEDULED && (scheduled!=null || release!=null || confirmation!=null)) throw new IllegalArgumentException("Only Scheduled orders have scheduled times");
        Order order=switch(type) {
            case STANDARD -> new StandardOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
            case EXPRESS -> new ExpressOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
            case SCHEDULED -> new ScheduledOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,scheduled,release,confirmation);
        };
        order.restoreTripDistance(trip);return order;
    }
}
