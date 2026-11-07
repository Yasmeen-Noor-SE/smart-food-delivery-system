package com.example.smartfooddeliverysystem.service.notification;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.notification.Notification.NotificationType;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Observable;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class OrderNotificationListenerTest {
    private static final long ORDER_ID = 100L;
    private static final long CUSTOMER_ID = 5L;
    private static final String CUSTOMER_EMAIL = "sameera@example.test";
    private EmailService email;
    private OrderRepository orders;
    private UserRepository users;
    private OrderEventPublisher publisher;
    private OrderNotificationListener listener;

    @BeforeEach
    void setUp() {
        email = mock(EmailService.class);
        orders = mock(OrderRepository.class);
        users = mock(UserRepository.class);
        publisher = mock(OrderEventPublisher.class);
        listener = new OrderNotificationListener(email, orders, users);
    }

    @Test
    void testConfirmedOrderEmailsCustomer() {
        arrangeEvent(OrderStatus.CONFIRMED);
        arrangeCustomer();

        listener.update(publisher, null);

        verify(email).sendEmail(CUSTOMER_EMAIL, "Order confirmed (#100)",
                "Dear Sameera,\n\nYour order #100 has been confirmed.\n\nBest regards,\nSmart Food Delivery Team");
    }

    @Test
    void testDeliveredOrderEmailsCustomer() {
        arrangeEvent(OrderStatus.DELIVERED);
        arrangeCustomer();

        listener.update(publisher, null);

        verify(email).sendEmail(CUSTOMER_EMAIL, "Order delivered (#100)",
                "Dear Sameera,\n\nYour order #100 has been delivered.\n\nBest regards,\nSmart Food Delivery Team");
    }

    @Test
    void testIgnoresDriverAssignment() {
        when(publisher.getEvent()).thenReturn(OrderEvent.driverAssigned(ORDER_ID));

        listener.update(publisher, null);

        verifyNoInteractions(orders, users, email);
    }

    @Test
    void testIgnoresUnrelatedObservable() {
        listener.update(new Observable(), null);

        verifyNoInteractions(orders, users, email);
    }

    @Test
    void testIgnoresMissingEvent() {
        listener.update(publisher, null);

        verifyNoInteractions(orders, users, email);
    }

    @Test
    void testIgnoresEventWithoutOrderId() {
        OrderEvent event = mock(OrderEvent.class);
        when(event.orderId()).thenReturn(null);
        when(event.type()).thenReturn(NotificationType.ORDER_CONFIRMED);
        when(publisher.getEvent()).thenReturn(event);

        listener.update(publisher, null);

        verifyNoInteractions(orders, users, email);
    }

    @Test
    void testIgnoresEventWithoutType() {
        OrderEvent event = mock(OrderEvent.class);
        when(event.orderId()).thenReturn(ORDER_ID);
        when(publisher.getEvent()).thenReturn(event);

        listener.update(publisher, null);

        verifyNoInteractions(orders, users, email);
    }

    @Test
    void testDoesNotEmailWhenOrderIsMissing() {
        arrangeEvent(OrderStatus.CONFIRMED);
        when(orders.findById(ORDER_ID)).thenReturn(Optional.empty());

        listener.update(publisher, null);

        verify(orders).findById(ORDER_ID);
        verifyNoInteractions(users, email);
    }

    @Test
    void testDoesNotEmailWhenCustomerIsMissing() {
        arrangeEvent(OrderStatus.DELIVERED);
        arrangeOrder();
        when(users.findById(CUSTOMER_ID)).thenReturn(Optional.empty());

        listener.update(publisher, null);

        verify(users).findById(CUSTOMER_ID);
        verifyNoInteractions(email);
    }

    @Test
    void testContainsEmailFailure() {
        arrangeEvent(OrderStatus.DELIVERED);
        arrangeCustomer();
        doThrow(new RuntimeException("SMTP unavailable")).when(email)
                .sendEmail(eq(CUSTOMER_EMAIL), anyString(), anyString());

        assertDoesNotThrow(() -> listener.update(publisher, null));

        verify(email).sendEmail(eq(CUSTOMER_EMAIL), anyString(), anyString());
    }

    private void arrangeEvent(OrderStatus status) {
        when(publisher.getEvent()).thenReturn(OrderEvent.statusChanged(ORDER_ID, status));
    }

    private void arrangeOrder() {
        Order order = mock(Order.class);
        when(order.getCustomerId()).thenReturn(CUSTOMER_ID);
        when(orders.findById(ORDER_ID)).thenReturn(Optional.of(order));
    }

    private void arrangeCustomer() {
        arrangeOrder();
        User customer = mock(User.class);
        when(customer.getFullName()).thenReturn("Sameera");
        when(customer.getEmail()).thenReturn(CUSTOMER_EMAIL);
        when(users.findById(CUSTOMER_ID)).thenReturn(Optional.of(customer));
    }
}
