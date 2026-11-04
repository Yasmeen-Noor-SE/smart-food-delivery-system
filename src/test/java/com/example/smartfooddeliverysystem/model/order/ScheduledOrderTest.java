package com.example.smartfooddeliverysystem.model.order;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import static org.junit.jupiter.api.Assertions.*;

class ScheduledOrderTest {
    private static final Instant NOW=Instant.parse("2026-11-04T09:50:00+02:00");
    private ScheduledOrder scheduled(OrderPriceBreakdown bill,Instant target,Instant release) { return new ScheduledOrder(1L,6L,2L,OrderStatus.PENDING,"AL-mreej",32.2168,35.2632,bill,NOW,List.of(),null,target,release); }
    private OrderPriceBreakdown bill() { return new OrderPriceBreakdown(new BigDecimal("27.50"),new BigDecimal("4.25"),0.0); }

    @Test
    void testTypeAndLegacyConfirmation() throws Exception {
        var value=scheduled(bill(),NOW.plusSeconds(7200),NOW.plusSeconds(5400));
        assertEquals(OrderType.SCHEDULED,value.getType());
        assertEquals(NOW,value.getConfirmationOpenAt());
    }

    @Test
    void testExplicitConfirmationAndTimeBoundaries() throws Exception {
        var value=new ScheduledOrder(1L,6L,2L,OrderStatus.PENDING,"AL-mreej",32.2168,35.2632,bill(),NOW,List.of(),null,NOW.plusSeconds(7200),NOW.plusSeconds(5400),NOW.plusSeconds(1800));
        assertFalse(value.isConfirmationOpen(NOW));
        assertTrue(value.isConfirmationOpen(NOW.plusSeconds(1800)));
        assertFalse(value.isReleased(NOW));
        assertTrue(value.isReleased(NOW.plusSeconds(5400)));
        assertDoesNotThrow(()->value.validatePlacement(NOW.plusSeconds(5400)));
    }

    @Test
    void testRejectsPast() throws Exception {
        var value=scheduled(bill(),NOW.minusSeconds(1),NOW.minusSeconds(60));
        assertThrows(IllegalArgumentException.class,()->value.validatePlacement(NOW));
    }

    @Test
    void testRejectsInsufficientNotice() throws Exception {
        var value=scheduled(bill(),NOW.plusSeconds(60),NOW.minusSeconds(1));
        assertThrows(IllegalArgumentException.class,()->value.validatePlacement(NOW));
    }

    @Test
    void testRejectsExpressPricing() throws Exception {
        var bill=new OrderPriceBreakdown(new BigDecimal("27.50"),new BigDecimal("4.25"),0.0,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,new BigDecimal("4.25"),OrderType.EXPRESS,null,true,null);
        assertThrows(IllegalArgumentException.class,()->scheduled(bill,NOW.plusSeconds(60),NOW));
    }
}
