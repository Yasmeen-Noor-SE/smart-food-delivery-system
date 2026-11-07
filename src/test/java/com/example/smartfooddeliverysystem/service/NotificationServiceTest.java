package com.example.smartfooddeliverysystem.service;

import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import java.sql.*;
import com.example.smartfooddeliverysystem.model.notification.*;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import io.github.cdimascio.dotenv.Dotenv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationServiceTest {
    private static final Instant NOW=Instant.parse("2026-11-07T17:26:00+02:00");

    private User customer=new User(5L,"sameera@example.test","hash","sameera","1234567",User.Role.CUSTOMER,true,NOW);
    private User manager=new User(7L,"sameera@example.test","hash","sameera","1234567",User.Role.MANAGER,true,NOW);
    private ApplicationTime time=new ApplicationTime(Clock.fixed(NOW,ZoneOffset.UTC),ZoneOffset.UTC);
    private NotificationRepository repository=mock(NotificationRepository.class);
    private NotificationService service=new NotificationService(repository);

    @Test
    void testDelegatesCustomerOperations() throws Exception {
        when(repository.countUnread(5L)).thenReturn(3L);
        when(repository.markAsRead(1L,5L)).thenReturn(true);
        when(repository.markAllAsRead(5L)).thenReturn(4);
        assertEquals(3,service.countUnread(customer));
        assertTrue(service.markAsRead(customer,1L));
        assertEquals(4,service.markAllAsRead(customer));
        service.getNotifications(customer,20,0);
        verify(repository).findByRecipient(5L,20,0);
        service.getNotificationsBefore(customer,20,NOW,1L);
        verify(repository).findBefore(5L,20,NOW,1L);
        service.getNotificationsBefore(customer,20,null,null);
    }

    @Test
    void testRejectsNullCustomer() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.countUnread(null));
    }

    @Test
    void testRejectsMissingIdCustomer() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.countUnread(new User(null,"e","h","n","p",User.Role.CUSTOMER,true,NOW)));
    }

    @Test
    void testRejectsZeroIdCustomer() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.countUnread(new User(0L,"e","h","n","p",User.Role.CUSTOMER,true,NOW)));
    }

    @Test
    void testRejectsInactiveCustomer() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.countUnread(new User(5L,"e","h","n","p",User.Role.CUSTOMER,false,NOW)));
    }

    @Test
    void testRejectsWrongRoleCustomer() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.countUnread(manager));
    }

    @Test
    void testRejectsLowLimit() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotifications(customer,0,0));
    }

    @Test
    void testRejectsHighLimit() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotifications(customer,101,0));
    }

    @Test
    void testRejectsOffset() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotifications(customer,20,-1));
    }

    @Test
    void testRejectsCursorLowLimit() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotificationsBefore(customer,0,null,null));
    }

    @Test
    void testRejectsCursorHighLimit() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotificationsBefore(customer,101,null,null));
    }

    @Test
    void testRejectsMissingCursorId() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotificationsBefore(customer,20,NOW,null));
    }

    @Test
    void testRejectsMissingCursorDate() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotificationsBefore(customer,20,null,1L));
    }

    @Test
    void testRejectsZeroCursorId() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getNotificationsBefore(customer,20,NOW,0L));
    }

    @Test
    void testRejectsNullReadId() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.markAsRead(customer,null));
    }

    @Test
    void testRejectsZeroReadId() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.markAsRead(customer,0L));
    }

    @Test
    void testEventRequiresTransaction() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.onOrderEvent(null,OrderEvent.driverAssigned(1L)));
        Connection c=mock(Connection.class);
        when(c.getAutoCommit()).thenReturn(true);
        assertThrows(IllegalArgumentException.class,()->service.onOrderEvent(c,OrderEvent.driverAssigned(1L)));
    }

    @Test
    void testObserverSavesEventInTransaction() throws Exception {
        Connection c=mock(Connection.class);
        OrderEvent event=OrderEvent.driverAssigned(1L);
        new OrderEventPublisher(service).publish(c,event);
        verify(repository).createForOrder(c,event);
    }

    @Test
    void testObserverWrapsSqlFailure() throws Exception {
        Connection c=mock(Connection.class);
        doThrow(new SQLException("save failed")).when(repository).createForOrder(eq(c),any());
        OrderEventPublisher subject=mock(OrderEventPublisher.class);
        when(subject.getTransaction()).thenReturn(c);
        when(subject.getEvent()).thenReturn(OrderEvent.driverAssigned(1L));
        assertInstanceOf(SQLException.class,assertThrows(IllegalStateException.class,()->service.update(subject,null)).getCause());
    }

    @Test
    void testOrderEventsRegistersInAppAndEmailObservers() throws Exception {
        Dotenv configuration = mock(Dotenv.class);
        when(configuration.get("EMAIL_USERNAME")).thenReturn("orders@example.test");
        when(configuration.get("EMAIL_PASSWORD")).thenReturn("test-password");
        Connection transaction = mock(Connection.class);
        Order order = mock(Order.class);
        when(order.getCustomerId()).thenReturn(5L);
        OrderEvent event = OrderEvent.statusChanged(100L, OrderStatus.CONFIRMED);

        try (var dotenv = mockStatic(Dotenv.class);
             var notificationRepositories = mockConstruction(NotificationRepository.class);
             var orderRepositories = mockConstruction(OrderRepository.class,
                     (mock, context) -> when(mock.findById(100L)).thenReturn(Optional.of(order)));
             var userRepositories = mockConstruction(UserRepository.class,
                     (mock, context) -> when(mock.findById(5L)).thenReturn(Optional.of(customer)));
             var emailServices = mockConstruction(EmailService.class)) {
            dotenv.when(Dotenv::load).thenReturn(configuration);
            OrderEventPublisher events = NotificationService.orderEvents();

            events.publish(transaction, event);

            verify(notificationRepositories.constructed().get(0)).createForOrder(transaction, event);
            verify(orderRepositories.constructed().get(0)).findById(100L);
            verify(userRepositories.constructed().get(0)).findById(5L);
            verify(emailServices.constructed().get(0))
                    .sendEmail(eq(customer.getEmail()), eq("Order confirmed (#100)"), anyString());
        }
    }

    @Test
    void testRejectsWrongSubjectAndNullEvent() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.update(new Observable(),null));
        assertThrows(NullPointerException.class,()->service.onOrderEvent(mock(Connection.class),null));
        assertThrows(NullPointerException.class,()->new NotificationService(null));
    }
}
