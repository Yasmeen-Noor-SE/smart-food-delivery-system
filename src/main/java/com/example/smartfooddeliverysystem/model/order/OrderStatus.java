package com.example.smartfooddeliverysystem.model.order;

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
