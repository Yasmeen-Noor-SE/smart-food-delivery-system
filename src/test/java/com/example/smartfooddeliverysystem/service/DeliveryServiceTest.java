package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.DeliveryRepository;
import com.example.smartfooddeliverysystem.repository.DriverRepository;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import com.example.smartfooddeliverysystem.service.dto.DriverDetailsRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Observable;
import java.util.Observer;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeliveryServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-06T10:00:00Z");
    private static final String QUEUE_WARNING = "Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";
    private DriverRepository drivers;
    private OrderService orders;
    private OrderRepository orderRepository;
    private RestaurantRepository restaurants;
    private DeliveryRepository deliveries;
    private SettingsRepository settings;
    private PaymentService payments;
    private DeliveryService service;
    private User admin;
    private User manager;

    @BeforeEach
    void setUp() {
        drivers = mock(DriverRepository.class);
        orders = mock(OrderService.class);
        orderRepository = mock(OrderRepository.class);
        restaurants = mock(RestaurantRepository.class);
        deliveries = mock(DeliveryRepository.class);
        settings = mock(SettingsRepository.class);
        payments = mock(PaymentService.class);
        service = new DeliveryService(drivers, orders, orderRepository, restaurants, deliveries, settings, payments);
        admin = user(8L, Role.ADMIN, true);
        manager = user(7L, Role.MANAGER, true);
    }


    @Test
    void testGetAssignedDriverReturnsRepositoryDriver() {
        arrangeOwnedOrder(OrderStatus.READY, 9L);
        Driver assigned = driver(VehicleType.CAR, DriverStatus.BUSY, null);
        when(drivers.findById(9L)).thenReturn(Optional.of(assigned));

        assertEquals(Optional.of(assigned), service.getAssignedDriver(manager, 100L));
    }

    @Test
    void testGetAssignedDriverReturnsEmptyForUnassignedOrder() {
        arrangeOwnedOrder(OrderStatus.READY, null);

        assertTrue(service.getAssignedDriver(manager, 100L).isEmpty());
        verifyNoInteractions(drivers);
    }

    @Test
    void testGetAssignedDriverRejectsMissingOrder() {
        assertThrows(IllegalArgumentException.class, () -> service.getAssignedDriver(manager, 100L));
    }

    @Test
    void testGetAssignedDriverRejectsAnotherManagersOrder() {
        arrangeOwnedOrder(OrderStatus.READY, 9L);

        assertThrows(IllegalArgumentException.class,
                () -> service.getAssignedDriver(user(99L, Role.MANAGER, true), 100L));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAdvanceOrderRejectsStaleStatus() {
        arrangeOwnedOrder(OrderStatus.CONFIRMED, null);

        assertThrows(IllegalArgumentException.class, () -> service.advanceOrder(manager, 100L, OrderStatus.PENDING));
        verifyNoInteractions(orders, deliveries);
    }

    @Test
    void testAdvanceOrderRejectsTerminalStatus() {
        arrangeOwnedOrder(OrderStatus.DELIVERED, 9L);

        assertThrows(IllegalArgumentException.class, () -> service.advanceOrder(manager, 100L, OrderStatus.DELIVERED));
    }

    @Test
    void testAdvanceOrderRecordsPickupForReadyAssignedOrder() {
        arrangeOwnedOrder(OrderStatus.READY, 9L);
        when(deliveries.recordPickup(100L, 7L)).thenReturn(true);

        var result = service.advanceOrder(manager, 100L, OrderStatus.READY);

        assertNull(result.value());
        assertNull(result.warning());
        verify(deliveries).recordPickup(100L, 7L);
        verifyNoInteractions(orders, settings);
    }

    @Test
    void testAdvanceOrderRejectsPickupWithoutDriver() {
        arrangeOwnedOrder(OrderStatus.READY, null);

        assertThrows(IllegalArgumentException.class, () -> service.advanceOrder(manager, 100L, OrderStatus.READY));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAdvanceOrderReportsPickupConflict() {
        arrangeOwnedOrder(OrderStatus.READY, 9L);

        var error = assertThrows(IllegalArgumentException.class,
                () -> service.advanceOrder(manager, 100L, OrderStatus.READY));

        assertEquals("Order, driver, or ownership changed. Refresh and try again.", error.getMessage());
    }

    @Test
    void testAdvanceOrderRequiresCashWorkflowForDeliveryCompletion() {
        arrangeOwnedOrder(OrderStatus.OUT_FOR_DELIVERY, 9L);

        var error = assertThrows(IllegalArgumentException.class,
                () -> service.advanceOrder(manager, 100L, OrderStatus.OUT_FOR_DELIVERY));

        assertEquals("Cash collection is required before completing delivery. Use the cash-payment workflow.", error.getMessage());
        verifyNoInteractions(payments);
    }

    @Test
    void testAdvancePendingOrderDelegatesWithoutDispatching() {
        arrangeOwnedOrder(OrderStatus.PENDING, null);

        assertNull(service.advanceOrder(manager, 100L, OrderStatus.PENDING).warning());

        verify(orders).advanceManagerOrder(100L, manager, OrderStatus.PENDING);
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAdvancePreparingOrderDispatchesAfterStatusChange() {
        arrangeOwnedOrder(OrderStatus.PREPARING, null);
        arrangeEmptyQueue();

        assertNull(service.advanceOrder(manager, 100L, OrderStatus.PREPARING).warning());

        var operations = inOrder(orders, deliveries);
        operations.verify(orders).advanceManagerOrder(100L, manager, OrderStatus.PREPARING);
        operations.verify(deliveries).assignNext(any(), isNull());
    }

    @Test
    void testAdvancePreparingOrderPreservesCommittedChangeOnDispatchFailure() {
        arrangeOwnedOrder(OrderStatus.PREPARING, null);
        arrangeQueueFailure();

        assertEquals("The change was saved. " + QUEUE_WARNING,
                service.advanceOrder(manager, 100L, OrderStatus.PREPARING).warning());
    }

    @Test
    void testAdvanceOrderDoesNotDispatchAfterStatusUpdateFailure() {
        arrangeOwnedOrder(OrderStatus.PREPARING, null);
        var failure = new IllegalArgumentException("Changed");
        doThrow(failure).when(orders).advanceManagerOrder(100L, manager, OrderStatus.PREPARING);

        assertSame(failure, assertThrows(IllegalArgumentException.class,
                () -> service.advanceOrder(manager, 100L, OrderStatus.PREPARING)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testCompleteCashDeliveryReturnsPaymentAndDispatchesAfterCollection() {
        arrangeOwnedOrder(OrderStatus.OUT_FOR_DELIVERY, 9L);
        arrangeEmptyQueue();
        Payment paid = new Payment(1L, 100L, Payment.PaymentMethod.CASH, Payment.PaymentStatus.PAID,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ZERO, 7L, NOW, NOW);
        when(payments.collectCashAndCompleteDelivery(manager, 100L, BigDecimal.TEN, true)).thenReturn(paid);

        var result = service.completeCashDelivery(manager, 100L, BigDecimal.TEN, true);

        assertSame(paid, result.value());
        assertNull(result.warning());
        var operations = inOrder(payments, deliveries);
        operations.verify(payments).collectCashAndCompleteDelivery(manager, 100L, BigDecimal.TEN, true);
        operations.verify(deliveries).assignNext(any(), isNull());
    }

    @Test
    void testCompleteCashDeliveryDoesNotDispatchAfterPaymentFailure() {
        arrangeOwnedOrder(OrderStatus.OUT_FOR_DELIVERY, 9L);
        var failure = new IllegalArgumentException("Confirm collection");
        when(payments.collectCashAndCompleteDelivery(manager, 100L, BigDecimal.TEN, false)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalArgumentException.class,
                () -> service.completeCashDelivery(manager, 100L, BigDecimal.TEN, false)));
        verifyNoInteractions(deliveries);
    }


    @Test
    void testSaveNewAvailableDriverTriggersDispatch() {
        arrangeEmptyQueue();
        Driver saved = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        when(drivers.create(any())).thenReturn(saved);

        var result = service.saveDriver(admin, null, request(VehicleType.CAR, DriverStatus.AVAILABLE, null));

        assertSame(saved, result.value());
        assertNull(result.warning());
        verify(deliveries).assignNext(any(), isNull());
    }

    @Test
    void testSaveExistingOfflineDriverDoesNotDispatch() {
        Driver current = arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        when(drivers.update(any(), eq(4L))).thenReturn(Optional.of(current));

        var result = service.saveDriver(admin, current, request(VehicleType.CAR, DriverStatus.OFFLINE, null));

        assertSame(current, result.value());
        assertNull(result.warning());
        verifyNoInteractions(deliveries);
    }

    @Test
    void testChangeAvailabilityReturnsUpdatedDriverAndNotifiesQueue() {
        arrangeEmptyQueue();
        Driver current = arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        Driver saved = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        when(drivers.changeAvailability(9L, 4, DriverStatus.AVAILABLE)).thenReturn(Optional.of(saved));

        var result = service.changeAvailability(admin, current, DriverStatus.AVAILABLE);

        assertSame(saved, result.value());
        assertNull(result.warning());
        verify(deliveries).assignNext(any(), isNull());
    }


    @Test
    void testDriverAvailabilityNotifiesObserverWithItsDriver() {
        Driver available = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        var subject = new DeliveryService.DriverAvailability(available);
        Observer observer = mock(Observer.class);
        subject.addObserver(observer);

        subject.available();

        assertSame(available, subject.getDriver());
        verify(observer).update(subject, null);
    }

    @Test
    void testDriverAvailabilityDoesNotNotifyForOfflineDriver() {
        var subject = new DeliveryService.DriverAvailability(driver(VehicleType.CAR, DriverStatus.OFFLINE, null));
        Observer observer = mock(Observer.class);
        subject.addObserver(observer);

        subject.available();

        verifyNoInteractions(observer);
    }

    @Test
    void testUpdateRejectsUnrelatedObservable() {
        assertThrows(IllegalArgumentException.class, () -> service.update(new Observable(), null));
        verifyNoInteractions(deliveries);
    }


    @Test
    void testGetAssignedDriverRejectsNullManager() {
        assertThrows(IllegalArgumentException.class, () -> service.getAssignedDriver(null, 100L));
        verifyNoInteractions(orderRepository, drivers);
    }

    @Test
    void testGetAssignedDriverRejectsInactiveManager() {
        assertThrows(IllegalArgumentException.class, () -> service.getAssignedDriver(user(7L, Role.MANAGER, false), 100L));
        verifyNoInteractions(orderRepository, drivers);
    }

    @Test
    void testGetAssignedDriverRejectsAdminRole() {
        assertThrows(IllegalArgumentException.class, () -> service.getAssignedDriver(admin, 100L));
        verifyNoInteractions(orderRepository, drivers);
    }

    @Test
    void testGetAssignedDriverRejectsNullId() {
        assertThrows(IllegalArgumentException.class, () -> service.getAssignedDriver(manager, null));
        verifyNoInteractions(orderRepository);
    }

    private void arrangeEmptyQueue() {
        when(settings.getStrategy()).thenReturn(AssignmentStrategyType.NEAREST);
    }

    private void arrangeQueueFailure() {
        when(settings.getStrategy()).thenThrow(new IllegalStateException("Dispatch unavailable"));
    }

    private void arrangeOwnedOrder(OrderStatus status, Long driverId) {
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order(status, driverId)));
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED)));
    }

    private Driver arrangeDriver(VehicleType type, DriverStatus status, Double range) {
        Driver current = driver(type, status, range);
        when(drivers.findById(9L)).thenReturn(Optional.of(current));
        return current;
    }

    private User user(Long id, Role role, boolean active) {
        return new User(id, "user@example.test", "unused", "User", "1234567", role, active, NOW);
    }

    private Driver driver(VehicleType type, DriverStatus status, Double range) {
        return Driver.create(9L, "Original", "1234567", 30, 34, 40, type, status, true, 4,
                NOW.minusSeconds(60), NOW, 30, 34, range);
    }

    private DriverDetailsRequest request(VehicleType type, DriverStatus status, Double range) {
        return new DriverDetailsRequest("Meera", "1234567", 31, 35, 50, type, status, range);
    }

    private Order order(OrderStatus status, Long driverId) {
        return Order.create(100L, 5L, 1L, status, "Al-athaar", 0, 0, BigDecimal.TEN, NOW, List.of(), driverId);
    }

    private Restaurant restaurant(RestaurantStatus status) {
        return new Restaurant(1L, 7L, "SoYummy", "Al-jeser", "Nablus", 0, 0, status,
                null, null, true, 10, BigDecimal.ZERO, NOW);
    }

    @Test
    void testCompatibilityApiDelegatesDriverAndDispatchOperations() {
        arrangeEmptyQueue();
        Driver current = arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        when(drivers.deactivate(9L, 4)).thenReturn(true);
        assertSame(current, service.getDriver(admin, 9L));
        service.searchDrivers(admin, "Meera");
        verify(drivers).searchActive("Meera");
        service.deactivateDriver(admin, 9L, 4);
        verify(drivers).deactivate(9L, 4);
        assertEquals(AssignmentStrategyType.NEAREST, service.getStrategy(admin));
        assertNull(service.setStrategy(admin, AssignmentStrategyType.NEAREST).warning());
        assertNull(service.retryDispatch(admin));
        assertNull(service.recoverWaitingOrders());
        service.setDriverSelectionStrategy((candidates, lat, lng) -> Optional.of(current));
        assertEquals(Optional.of(current), service.selectDriver(List.of(current), 0, 0));
    }

}

