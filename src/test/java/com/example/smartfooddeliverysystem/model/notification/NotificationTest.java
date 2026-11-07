package com.example.smartfooddeliverysystem.model.notification;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;

class NotificationTest {
    private static final Instant NOW=Instant.parse("2026-11-07T10:37:00+02:00");

    @Test
    void testReadStateDependsOnReadTimestamp() {
        assertFalse(new Notification(1L,5L,Notification.NotificationType.ORDER_READY,"title","message",100L,NOW,null).isRead());
        assertTrue(new Notification(1L,5L,Notification.NotificationType.ORDER_READY,"title","message",100L,NOW,NOW).isRead());
    }

    @Test
    void testTypesMapEveryStatusAndDescribeOrder() {
        for(OrderStatus status:OrderStatus.values()){var type=Notification.NotificationType.forStatus(status);assertEquals("ORDER_"+status.name(),type.name());assertFalse(type.getTitle().isBlank());assertTrue(type.messageFor(100L).contains("100"));}
        assertThrows(NullPointerException.class,()->Notification.NotificationType.forStatus(null));
    }
}

