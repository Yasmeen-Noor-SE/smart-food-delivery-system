package com.example.smartfooddeliverysystem.model.notification;

import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import java.util.Objects;

/** One event per lifecycle milestone; retries use the same deduplication key. */
public record OrderEvent(Long orderId, NotificationType type) {
    public OrderEvent {
        if (orderId == null || orderId <= 0) throw new IllegalArgumentException("Invalid order ID");
        Objects.requireNonNull(type, "Notification type is required");
    }

    public static OrderEvent statusChanged(Long orderId, OrderStatus status) {
        return new OrderEvent(orderId, NotificationType.forStatus(status));
    }

    public static OrderEvent driverAssigned(Long orderId) {
        return new OrderEvent(orderId, NotificationType.DRIVER_ASSIGNED);
    }

    public String eventKey() { return "order:" + orderId + ":" + type.name(); }
}
