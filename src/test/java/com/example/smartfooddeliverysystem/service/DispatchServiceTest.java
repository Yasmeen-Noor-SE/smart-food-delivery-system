package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask;
import com.example.smartfooddeliverysystem.model.delivery.DriverSelectionStrategy;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.DeliveryRepository;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DispatchServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-06T13:47:00+02:00");
    private static final String QUEUE_WARNING = "Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";
    private OrderRepository orderRepository;
    private RestaurantRepository restaurants;
    private DeliveryRepository deliveries;
    private SettingsRepository settings;
    private DispatchService service;
    private User admin;
    private User manager;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        restaurants = mock(RestaurantRepository.class);
        deliveries = mock(DeliveryRepository.class);
        settings = mock(SettingsRepository.class);
        service = new DispatchService(orderRepository,restaurants,deliveries,settings);
        admin = user(8L, Role.ADMIN, true);
        manager = user(7L, Role.MANAGER, true);
    }

    @Test
    void testSelectDriverDelegatesToSelectedStrategy() {
        DriverSelectionStrategy strategy = mock(DriverSelectionStrategy.class);
        Driver chosen = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        List<Driver> candidates = List.of(chosen);
        when(strategy.select(candidates, 1, 2)).thenReturn(Optional.of(chosen));
        service.setDriverSelectionStrategy(strategy);

        Optional<Driver> result = service.selectDriver(candidates, 1, 2);

        assertEquals(Optional.of(chosen), result);
        verify(strategy).select(candidates, 1, 2);
    }

    @Test
    void testAssignDriverUsesRequestedStrategyAndReturnsAssignedDriver() {
        arrangeOwnedOrder(OrderStatus.READY, null);
        Driver chosen = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        DriverSelectionStrategy strategy = mock(DriverSelectionStrategy.class);
        when(strategy.select(List.of(chosen), 1, 2)).thenReturn(Optional.of(chosen));
        when(deliveries.assignNext(any(), eq(100L))).thenAnswer(call -> {
            DriverSelectionStrategy supplied = call.getArgument(0);
            return Optional.of(task(supplied.select(List.of(chosen), 1, 2).orElseThrow()));
        });

        assertSame(chosen, service.assignDriver(manager, 100L, strategy));

        verify(strategy).select(List.of(chosen), 1, 2);
        verify(deliveries).assignNext(any(), eq(100L));
    }

    @Test
    void testAssignDriverAllowsAdminForAnotherManagersRestaurant() {
        arrangeOwnedOrder(OrderStatus.READY, null);
        Driver chosen = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        when(deliveries.assignNext(any(), eq(100L))).thenReturn(Optional.of(task(chosen)));

        assertSame(chosen, service.assignDriver(admin, 100L, mock(DriverSelectionStrategy.class)));
    }

    @Test
    void testAssignDriverRejectsMissingOrder() {
        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(manager, 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAssignDriverRejectsAnotherManagersOrder() {
        arrangeOwnedOrder(OrderStatus.READY, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(user(99L, Role.MANAGER, true), 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAssignDriverRejectsUnapprovedManagerRestaurant() {
        arrangeOwnedOrder(OrderStatus.READY, null);
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.PENDING)));

        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(manager, 100L, mock(DriverSelectionStrategy.class)));
    }

    @Test
    void testAssignDriverRejectsAlreadyAssignedOrder() {
        arrangeOwnedOrder(OrderStatus.READY, 9L);

        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(manager, 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAssignDriverRejectsOrderNotReady() {
        arrangeOwnedOrder(OrderStatus.PREPARING, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(manager, 100L, mock(DriverSelectionStrategy.class)));
    }

    @Test
    void testAssignDriverReportsNoEligibleAssignment() {
        arrangeOwnedOrder(OrderStatus.READY, null);

        var error = assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(manager, 100L, mock(DriverSelectionStrategy.class)));

        assertEquals("No suitable driver is available, an earlier eligible order has priority, or the order changed. Refresh and retry.", error.getMessage());
    }

    @Test
    void testProcessWaitingOrdersCountsAssignmentsUntilQueueStops() {
        when(settings.getStrategy()).thenReturn(AssignmentStrategyType.NEAREST);
        Driver chosen = driver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        when(deliveries.assignNext(any(), isNull())).thenReturn(Optional.of(task(chosen)), Optional.of(task(chosen)), Optional.empty());

        assertEquals(2, service.processWaitingOrders());

        verify(deliveries, times(3)).assignNext(any(), isNull());
    }

    @Test
    void testProcessWaitingOrdersUsesConfiguredFastestStrategy() {
        when(settings.getStrategy()).thenReturn(AssignmentStrategyType.FASTEST);
        Driver slow = Driver.create(1L, "Slow", "1234567", 0, 0.01, 1, VehicleType.CAR, DriverStatus.AVAILABLE, true, 0, NOW, NOW);
        Driver fast = Driver.create(2L, "Fast", "1234567", 0, 0.02, 100, VehicleType.CAR, DriverStatus.AVAILABLE, true, 0, NOW, NOW);
        service.processWaitingOrders();
        ArgumentCaptor<DriverSelectionStrategy> strategy = ArgumentCaptor.forClass(DriverSelectionStrategy.class);
        verify(deliveries).assignNext(strategy.capture(), isNull());

        assertEquals(Optional.of(fast), strategy.getValue().select(List.of(slow, fast), 0, 0));
    }

    @Test
    void testSetStrategySavesBeforeDispatch() {
        arrangeEmptyQueue();

        var result = service.setStrategy(admin, AssignmentStrategyType.FASTEST);

        assertEquals(AssignmentStrategyType.FASTEST, result.value());
        assertNull(result.warning());
        var operations = inOrder(settings, deliveries);
        operations.verify(settings).setStrategy(AssignmentStrategyType.FASTEST);
        operations.verify(settings).getStrategy();
        operations.verify(deliveries).assignNext(any(), isNull());
    }

    @Test
    void testSetStrategyReturnsWarningWhenDispatchFailsAfterSave() {
        arrangeQueueFailure();

        var result = service.setStrategy(admin, AssignmentStrategyType.NEAREST);

        assertEquals(AssignmentStrategyType.NEAREST, result.value());
        assertEquals("The change was saved. " + QUEUE_WARNING, result.warning());
        verify(settings).setStrategy(AssignmentStrategyType.NEAREST);
    }

    @Test
    void testRetryDispatchAllowsAdminWithoutRestaurantLookup() {
        arrangeEmptyQueue();

        assertNull(service.retryDispatch(admin));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testRetryDispatchAllowsApprovedManager() {
        arrangeEmptyQueue();
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED)));

        assertNull(service.retryDispatch(manager));
        verify(deliveries).assignNext(any(), isNull());
    }

    @Test
    void testRetryDispatchRejectsUnapprovedRestaurant() {
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(RestaurantStatus.REJECTED)));

        assertThrows(IllegalArgumentException.class, () -> service.retryDispatch(manager));
    }

    @Test
    void testAssignDriverRejectsNullActor() {
        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(null, 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(orderRepository, deliveries);
    }

    @Test
    void testAssignDriverRejectsInactiveActor() {
        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(user(8L, Role.ADMIN, false), 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(orderRepository, deliveries);
    }

    @Test
    void testAssignDriverRejectsCustomer() {
        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(user(5L, Role.CUSTOMER, true), 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(orderRepository, deliveries);
    }

    @Test
    void testGetStrategyRejectsManagerRole() {
        assertThrows(IllegalArgumentException.class, () -> service.getStrategy(manager));
        verifyNoInteractions(settings);
    }

    @Test
    void testAssignDriverRejectsNullId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.assignDriver(admin, null, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(orderRepository, deliveries);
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

    private User user(Long id, Role role, boolean active) {
        return new User(id, "user@example.test", "unused", "User", "1234567", role, active, NOW);
    }

    private Driver driver(VehicleType type, DriverStatus status, Double range) {
        return Driver.create(9L, "sami", "1234567", 30, 34, 40, type, status, true, 4,
                NOW.minusSeconds(60), NOW, 30, 34, range);
    }

    private Order order(OrderStatus status, Long driverId) {
        return Order.create(100L, 5L, 1L, status, "Street", 0, 0, BigDecimal.TEN, NOW, List.of(), driverId);
    }

    private Restaurant restaurant(RestaurantStatus status) {
        return new Restaurant(1L, 7L, "Kitchen", "Street", "City", 0, 0, status,
                null, null, true, 10, BigDecimal.ZERO, NOW);
    }

    private DeliveryTask task(Driver driver) {
        return new DeliveryTask(100L, 0, 0, 0, 0, 1, OrderType.STANDARD, NOW, null, driver);
    }

    @Test
    void testGetStrategyReturnsSavedSelection() {
        when(settings.getStrategy()).thenReturn(AssignmentStrategyType.FASTEST);
        assertEquals(AssignmentStrategyType.FASTEST, service.getStrategy(admin));
    }

    @Test
    void testRetryRequiresActiveIdentifiedAccount() {
        assertThrows(IllegalArgumentException.class, () -> service.retryDispatch(null));
        assertThrows(IllegalArgumentException.class, () -> service.retryDispatch(user(null, Role.ADMIN, true)));
        assertThrows(IllegalArgumentException.class, () -> service.retryDispatch(user(8L, Role.ADMIN, false)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAssignmentRejectsMissingRestaurant() {
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order(OrderStatus.READY, null)));
        assertThrows(IllegalArgumentException.class, () -> service.assignDriver(admin, 100L, mock(DriverSelectionStrategy.class)));
        verifyNoInteractions(deliveries);
    }

    @Test
    void testAssignDriverRejectsNullStrategy() {
        assertThrows(IllegalArgumentException.class, () -> service.assignDriver(admin, 100L, null));
        verifyNoInteractions(deliveries);
    }
}
