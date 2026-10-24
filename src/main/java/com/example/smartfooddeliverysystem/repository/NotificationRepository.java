package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.notification.Notification;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface NotificationRepository {
    
    void createForOrder(Connection transaction, OrderEvent event) throws SQLException;
    List<Notification> findByRecipient(Long recipientUserId, int limit, int offset);
    List<Notification> findBefore(Long recipientUserId, int limit, java.time.Instant createdAt, Long id);
    long countUnread(Long recipientUserId);
    
    boolean markAsRead(Long notificationId, Long recipientUserId);
    int markAllAsRead(Long recipientUserId);
}
