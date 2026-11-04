package com.example.smartfooddeliverysystem.model.order;

import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    private static final Instant NOW = Instant.parse("2026-11-04T09:50:00+02:00");
    private Order order(OrderStatus status, Long driver) {
        return Order.create(100L, 6L, 1L, status, "AL-mreej", 32.2211, 35.2544, new BigDecimal("27.50"), NOW, List.of(), driver);
    }
    private OrderPriceBreakdown bill() {
        return new OrderPriceBreakdown(new BigDecimal("27.50"), new BigDecimal("4.25"), 2.0);
    }
    private Order restore(OrderType type, Instant target, Instant release, Double distance, Instant confirmation) {
        return Order.restore(100L, 6L, 1L, OrderStatus.PENDING, "AL-mreej", 32.2211, 35.2544, bill(), NOW,
                List.of(), 9L, type, target, release, distance, confirmation);
    }

    @Test
    void testLifecycleAdvancesOneStageAtATime() {
        OrderStatus[] stages = {OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.PREPARING,
                OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED};
        for (int i = 0; i < stages.length - 1; i++) {
            assertEquals(stages[i + 1], stages[i].nextLifecycleStatus());
            assertTrue(stages[i].canTransitionTo(stages[i + 1]));
        }
    }

    @Test
    void testCancellationAndTerminalStateRules() {
        assertTrue(OrderStatus.PENDING.canTransitionTo(OrderStatus.CANCELLED));
        assertFalse(OrderStatus.CONFIRMED.canTransitionTo(OrderStatus.CANCELLED));
        assertFalse(OrderStatus.PENDING.canTransitionTo(OrderStatus.READY));
        assertFalse(OrderStatus.PENDING.canTransitionTo(null));
        for (OrderStatus terminal : List.of(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
            assertTrue(terminal.isTerminal());
            assertFalse(terminal.canTransitionTo(OrderStatus.CONFIRMED));
            assertThrows(IllegalStateException.class, terminal::nextLifecycleStatus);
        }
    }

    @Test
    void testManagerCanOnlyAdvancePreparationStages() {
        for (OrderStatus status : List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.PREPARING)) {
            assertTrue(status.hasManagerAction());
            assertEquals(status.nextLifecycleStatus(), status.nextManagerStatus());
        }
        assertThrows(IllegalStateException.class, OrderStatus.READY::nextManagerStatus);
    }

    @Test
    void testPickupAndDeliveryRequireCorrectStageAndAssignedDriver() {
        assertTrue(order(OrderStatus.READY, 9L).canRecordPickup());
        assertFalse(order(OrderStatus.READY, null).canRecordPickup());
        assertFalse(order(OrderStatus.PENDING, 9L).canRecordPickup());
        assertTrue(order(OrderStatus.OUT_FOR_DELIVERY, 9L).canRecordDelivery());
        assertFalse(order(OrderStatus.OUT_FOR_DELIVERY, null).canRecordDelivery());
        assertFalse(order(OrderStatus.READY, 9L).canRecordDelivery());
        assertTrue(order(OrderStatus.PENDING, null).canConfirm());
        assertFalse(order(OrderStatus.CONFIRMED, null).canConfirm());
    }

    @Test
    void testFactoriesPreserveIdentityPricingAndOrderType() {
        Order standard = restore(OrderType.STANDARD, null, null, 3.0, null);
        assertInstanceOf(StandardOrder.class, standard);
        assertEquals(100L, standard.getId());
        assertEquals(6L, standard.getCustomerId());
        assertEquals(1L, standard.getRestaurantId());
        assertEquals("AL-mreej", standard.getDeliveryAddress());
        assertEquals(32.2211, standard.getDeliveryLatitude());
        assertEquals(35.2544, standard.getDeliveryLongitude());
        assertEquals(NOW, standard.getCreatedAt());
        assertEquals(9L, standard.getDriverId());
        assertEquals(bill(), standard.getPricing());
        assertEquals(new BigDecimal("31.75"), standard.getTotalAmount());
        assertEquals(new BigDecimal("27.50"), standard.getFoodSubtotal());
        assertEquals(new BigDecimal("4.25"), standard.getDeliveryFee());
        assertEquals(2.0, standard.getDeliveryDistanceKm());
        assertEquals(3.0, standard.getAssignedTripDistanceKm());
        assertEquals(OrderStatus.PENDING, standard.getStatus());
        var expressBill = new OrderPriceBreakdown(new BigDecimal("27.50"), new BigDecimal("4.25"), 0.0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("4.25"), OrderType.EXPRESS, null, true, null);
        assertInstanceOf(ExpressOrder.class, Order.create(1L, 6L, 2L, OrderStatus.PENDING,
                "AL-mreej", 32.2168, 35.2632, expressBill, NOW, List.of(), null));
    }

    @Test
    void testOrderKeepsImmutableCopyOfItems() {
        List<OrderItem> items = new ArrayList<>();
        items.add(new OrderItem(10L, "caesar salad", new BigDecimal("27.50"), 1));
        Order value = Order.create(1L, 6L, 2L, OrderStatus.PENDING, "AL-mreej", 32.2168, 35.2632, new BigDecimal("27.50"), NOW, items);
        items.clear();
        assertEquals(1, value.getItems().size());
        assertThrows(UnsupportedOperationException.class, () -> value.getItems().clear());
    }

    @Test
    void testScheduledRestorationDerivesLegacyConfirmationTime() {
        Order value = Order.restore(1L, 6L, 2L, OrderStatus.PENDING, "AL-mreej", 32.2168, 35.2632, bill(), NOW,
                List.of(), null, OrderType.SCHEDULED, NOW.plusSeconds(7200), NOW.plusSeconds(5400), null);
        assertInstanceOf(ScheduledOrder.class, value);
        assertEquals(NOW, value.getConfirmationOpenAt());
        assertEquals(NOW.plusSeconds(7200), value.getScheduledFor());
        assertEquals(NOW.plusSeconds(5400), value.getPreparationReleaseAt());
    }

    @Test
    void testScheduledManagerActionsRespectOpeningTimes() {
        Order value = restore(OrderType.SCHEDULED, NOW.plusSeconds(7200), NOW.plusSeconds(5400), null, NOW.plusSeconds(1800));
        assertFalse(value.isManagerActionOpen(NOW));
        assertTrue(value.isManagerActionOpen(NOW.plusSeconds(1800)));
        assertFalse(order(OrderStatus.DELIVERED, 9L).isManagerActionOpen(NOW));
        assertTrue(order(OrderStatus.CONFIRMED, null).isManagerActionOpen(NOW));
    }

    @Test
    void testStandardOrdersAreImmediatelyReleased() {
        Order value = order(OrderStatus.PENDING, null);
        assertTrue(value.isReleased(NOW));
        assertTrue(value.isConfirmationOpen(NOW));
        assertDoesNotThrow(() -> value.validatePlacement(NOW));
    }

    @Test
    void testRestorationRejectsInvalidTripDistance() {
        assertThrows(IllegalArgumentException.class, () -> restore(OrderType.STANDARD, null, null, -1.0, null));
        assertThrows(IllegalArgumentException.class, () -> restore(OrderType.STANDARD, null, null, Double.NaN, null));
    }

    @Test
    void testOnlyScheduledOrdersAcceptScheduleFields() {
        assertThrows(NullPointerException.class, () -> restore(null, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> restore(OrderType.STANDARD, NOW, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> restore(OrderType.STANDARD, null, NOW, null, null));
        assertThrows(IllegalArgumentException.class, () -> restore(OrderType.STANDARD, null, null, null, NOW));
    }

    @Test
    void testScheduleMustHaveValidOrdering() {
        Order value = order(OrderStatus.PENDING, null);
        assertThrows(IllegalArgumentException.class, () -> value.setSchedule(null, NOW));
        assertThrows(IllegalArgumentException.class, () -> value.setSchedule(NOW, null));
        assertThrows(IllegalArgumentException.class, () -> value.setSchedule(NOW, NOW));
        value.setSchedule(NOW.plusSeconds(60), NOW);
        assertThrows(IllegalArgumentException.class, () -> value.setConfirmationOpenAt(null));
        assertThrows(IllegalArgumentException.class, () -> value.setConfirmationOpenAt(NOW));
    }
}
