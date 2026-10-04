package com.example.smartfooddeliverysystem.model.order;

public enum OrderStatus {
    PENDING("Pending"), CONFIRMED("Confirmed"), PREPARING("Preparing"), READY("Ready"),
    OUT_FOR_DELIVERY("Out for Delivery"), DELIVERED("Delivered"), CANCELLED("Cancelled");

    private final String displayName;
    OrderStatus(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }

    public OrderStatus nextManagerStatus() {
        switch (this) {
            case PENDING: return CONFIRMED;
            case CONFIRMED: return PREPARING;
            case PREPARING: return READY;
            default: throw new IllegalStateException("No restaurant action is available for " + displayName);
        }
    }
    public boolean hasManagerAction() {
        return this == PENDING || this == CONFIRMED || this == PREPARING;
    }
}
