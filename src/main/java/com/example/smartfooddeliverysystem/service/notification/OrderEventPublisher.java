package com.example.smartfooddeliverysystem.service.notification;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.repository.NotificationRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.NotificationService;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Synchronous Observer pattern: all observers finish before the mutation commits. */
public final class OrderEventPublisher {
    private final List<OrderEventObserver> observers;

    public OrderEventPublisher(OrderEventObserver... observers) {
        this.observers = List.of(observers);
    }

    public static OrderEventPublisher customerNotifications() {
        return new OrderEventPublisher(new NotificationService(new NotificationRepositoryPostgres()));
    }

    public void publish(Connection transaction, OrderEvent event) throws SQLException {
        for (OrderEventObserver observer : observers) observer.onOrderEvent(transaction, event);
    }
}
