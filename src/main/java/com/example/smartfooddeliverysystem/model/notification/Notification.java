package com.example.smartfooddeliverysystem.model.notification;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;

import java.time.Instant;


public record Notification(Long id, Long recipientUserId, NotificationType type,
                           String title, String message, Long relatedOrderId,
                           Instant createdAt, Instant readAt) {
    public enum NotificationType {
        ORDER_PENDING("Order placed", "Your order #%d has been placed and is pending confirmation."),
        ORDER_CONFIRMED("Order confirmed", "Your order #%d has been confirmed."),
        ORDER_PREPARING("Order being prepared", "Your order #%d is being prepared."),
        ORDER_READY("Order ready", "Your order #%d is ready for pickup."),
        ORDER_OUT_FOR_DELIVERY("Order on its way", "Your order #%d is out for delivery."),
        ORDER_DELIVERED("Order delivered", "Your order #%d has been delivered."),
        ORDER_CANCELLED("Order cancelled", "Your order #%d has been cancelled."),
        DRIVER_ASSIGNED("Driver assigned", "A driver has been assigned to your order #%d.");

        private final String title;
        private final String messageTemplate;

        NotificationType(String title, String messageTemplate) {
            this.title = title;
            this.messageTemplate = messageTemplate;
        }

        public String getTitle() { return title; }
        public String messageFor(Long orderId) { return String.format(messageTemplate, orderId); }
        public static NotificationType forStatus(OrderStatus status) {
            return valueOf("ORDER_" + java.util.Objects.requireNonNull(status).name());
        }
    }

    public boolean isRead() { return readAt != null; }
}
