package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;

import com.example.smartfooddeliverysystem.model.notification.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.NotificationRepository;
import java.util.Observer;
import java.util.Observable;

import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import com.example.smartfooddeliverysystem.service.notification.OrderNotificationListener;
import io.github.cdimascio.dotenv.Dotenv;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;


public class NotificationService implements Observer {
    private final NotificationRepository repository;

    public static OrderEventPublisher orderEvents(

    ) {
        OrderEventPublisher subject = new OrderEventPublisher();
        subject.addObserver(new NotificationService(new NotificationRepository()));

        Dotenv dotenv = Dotenv.load();
       String username = dotenv.get("EMAIL_USERNAME");
       String password = dotenv.get("EMAIL_PASSWORD");

        subject.addObserver(new OrderNotificationListener(
                new EmailService(username,password),
                new OrderRepository(subject),
                new UserRepository()
        ));


        return subject;
    }

    public NotificationService(NotificationRepository repository) { this.repository = Objects.requireNonNull(repository); }


    @Override
    public void update(Observable subject, Object argument) {
        if (!(subject instanceof OrderEventPublisher change))
            throw new IllegalArgumentException("An order event subject is required");
        try {
            onOrderEvent(change.getTransaction(), change.getEvent());
        } catch (SQLException error) {
            throw new IllegalStateException("Could not save the order notification", error);
        }
    }

    public void onOrderEvent(Connection transaction, OrderEvent event) throws SQLException {
        if (transaction == null || transaction.getAutoCommit())
            throw new IllegalArgumentException("Notification generation requires an active transaction");
        repository.createForOrder(transaction, Objects.requireNonNull(event));
    }

    public List<Notification> getNotifications(User customer, int limit, int offset) {
        Long userId = requireCustomer(customer);
        if (limit < 1 || limit > 100 || offset < 0) throw new IllegalArgumentException("Use a limit from 1 to 100 and a non-negative offset");
        return repository.findByRecipient(userId, limit, offset);
    }

    public List<Notification> getNotificationsBefore(User customer, int limit, java.time.Instant createdAt, Long id) {
        Long userId = requireCustomer(customer);
        if (limit < 1 || limit > 100 || (createdAt == null) != (id == null) || (id != null && id <= 0))
            throw new IllegalArgumentException("Invalid notification page or cursor");
        return repository.findBefore(userId, limit, createdAt, id);
    }

    public long countUnread(User customer) { return repository.countUnread(requireCustomer(customer)); }

    public boolean markAsRead(User customer, Long notificationId) {
        Long userId = requireCustomer(customer);
        if (notificationId == null || notificationId <= 0) throw new IllegalArgumentException("Invalid notification ID");
        return repository.markAsRead(notificationId, userId);
    }

    public int markAllAsRead(User customer) { return repository.markAllAsRead(requireCustomer(customer)); }

    private Long requireCustomer(User customer) {
        if (customer == null || customer.getId() == null || customer.getId() <= 0 || !customer.isActive() || customer.getRole() != Role.CUSTOMER)
            throw new IllegalArgumentException("An active customer account is required");
        return customer.getId();
    }
}
