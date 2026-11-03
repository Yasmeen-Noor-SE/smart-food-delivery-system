package com.example.smartfooddeliverysystem.service.notification;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.notification.Notification.NotificationType;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.service.EmailService;

import java.util.Observable;
import java.util.Observer;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class OrderNotificationListener implements Observer {
    private static final Logger LOG = Logger.getLogger(OrderNotificationListener.class.getName());

    private final EmailService emailService;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public OrderNotificationListener(EmailService emailService, OrderRepository orderRepository, UserRepository userRepository) {
        this.emailService = Objects.requireNonNull(emailService, "EmailService is required");
        this.orderRepository = Objects.requireNonNull(orderRepository, "OrderRepository is required");
        this.userRepository = Objects.requireNonNull(userRepository, "UserRepository is required");
    }

    @Override
    public void update(Observable subject, Object argument) {
        if (!(subject instanceof OrderEventPublisher publisher)) {
            return;
        }

        OrderEvent event = publisher.getEvent();
        if (event == null || event.orderId() == null || event.type() == null) {
            return;
        }

        Long orderId = event.orderId();

        try {
            NotificationType type = event.type();
            if (type == NotificationType.ORDER_CONFIRMED || type == NotificationType.ORDER_DELIVERED) {
                orderRepository.findById(orderId).ifPresent(order -> {
                    userRepository.findById(order.getCustomerId()).ifPresent(customer -> {
                        String subjectLine = type.getTitle() + " (#" + orderId + ")";
                        String body = "Dear " + customer.getFullName() + ",\n\n" +
                                type.messageFor(orderId) +
                                "\n\nBest regards,\nSmart Food Delivery Team";

                        emailService.sendEmail(customer.getEmail(), subjectLine, body);
                    });
                });
            }

        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to dispatch email notification for order #" + orderId, e);
        }
    }
}