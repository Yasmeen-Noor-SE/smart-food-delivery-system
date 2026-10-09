package com.example.smartfooddeliverysystem.model.notification;

import java.time.Instant;

/** Immutable snapshot; timestamps are absolute instants for UI-local formatting. */
public record Notification(Long id, Long recipientUserId, NotificationType type,
                           String title, String message, Long relatedOrderId,
                           Instant createdAt, Instant readAt) {
    public boolean isRead() { return readAt != null; }
}
