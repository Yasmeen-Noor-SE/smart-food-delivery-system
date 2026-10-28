package com.example.smartfooddeliverysystem.service.notification;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import java.util.Observable;
import java.util.Observer;
import java.util.Objects;
import java.sql.Connection;
import java.sql.SQLException;

public final class OrderEventPublisher extends Observable {
    private Connection transaction;
    private OrderEvent event;

    public OrderEventPublisher(Observer... observers) {
        for (Observer observer : observers) addObserver(observer);
    }

    public Connection getTransaction() { return transaction; }
    public OrderEvent getEvent() { return event; }

    public synchronized void publish(Connection transaction, OrderEvent event) throws SQLException {
        Objects.requireNonNull(transaction, "An order transaction is required");
        Objects.requireNonNull(event, "An order event is required");
        Connection previousTransaction = this.transaction;
        OrderEvent previousEvent = this.event;
        this.transaction = transaction;
        this.event = event;
        try {
            setChanged();
            notifyObservers();
        } catch (IllegalStateException error) {
            if (error.getCause() instanceof SQLException sql) throw sql;
            throw error;
        } finally {
            this.transaction = previousTransaction;
            this.event = previousEvent;
        }
    }
}
