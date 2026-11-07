package com.example.smartfooddeliverysystem.model.notification;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.notification.Notification.NotificationType;

class OrderEventTest {

    @Test
    void testFactoriesCreateExpectedKeys() {
        assertEquals(new OrderEvent(1L,NotificationType.DRIVER_ASSIGNED),OrderEvent.driverAssigned(1L));
        assertEquals("order:1:DRIVER_ASSIGNED",OrderEvent.driverAssigned(1L).eventKey());
        assertEquals(NotificationType.ORDER_READY,OrderEvent.statusChanged(1L,OrderStatus.READY).type());
    }

    @Test
    void testRejectsNullId() {
        assertThrows(IllegalArgumentException.class,()->new OrderEvent(null,NotificationType.ORDER_READY));
    }

    @Test
    void testRejectsZeroId() {
        assertThrows(IllegalArgumentException.class,()->new OrderEvent(0L,NotificationType.ORDER_READY));
    }

}
