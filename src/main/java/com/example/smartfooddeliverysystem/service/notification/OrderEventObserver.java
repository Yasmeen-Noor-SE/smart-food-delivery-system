package com.example.smartfooddeliverysystem.service.notification;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import java.sql.Connection;
import java.sql.SQLException;

/** Observers must use the supplied transaction and must not commit or close it. */
@FunctionalInterface
public interface OrderEventObserver {
    void onOrderEvent(Connection transaction, OrderEvent event) throws SQLException;
}
