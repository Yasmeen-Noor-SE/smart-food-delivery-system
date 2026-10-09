package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.notification.Notification;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface NotificationRepository {
    /** Insert using the order's persisted customer, in the caller's transaction. */
    void createForOrder(Connection transaction, OrderEvent event) throws SQLException;
    List<Notification> findByRecipient(Long recipientUserId, int limit, int offset);
    long countUnread(Long recipientUserId);
    /** True if this recipient owns the notification, even if it was already read. */
    boolean markAsRead(Long notificationId, Long recipientUserId);
    int markAllAsRead(Long recipientUserId);
}
