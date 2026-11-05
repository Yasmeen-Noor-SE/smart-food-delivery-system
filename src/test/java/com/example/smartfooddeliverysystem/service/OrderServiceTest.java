package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-05T01:00:00Z");
    private OrderRepository orders;
    private RestaurantRepository restaurants;
    private MenuItemRepository menu;
    private SettingsRepository settings;
    private PromotionService promotions;
    private ApplicationTime time;
    private OrderService service;
    private User manager;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepository.class);
        restaurants = mock(RestaurantRepository.class);
        menu = mock(MenuItemRepository.class);
        settings = mock(SettingsRepository.class);
        promotions = mock(PromotionService.class);
        time = new ApplicationTime(Clock.fixed(NOW, ZoneOffset.UTC), ZoneOffset.UTC);
        service = new OrderService(orders, restaurants, menu, settings, promotions, time);
        manager = user(7L, User.Role.MANAGER, true);
    }


    @Test
    void testValidateMinimumOrderValueAcceptsExactMinimum() {
        arrangeCatalog();

        assertDoesNotThrow(() -> service.validateMinimumOrderValue(1L, new BigDecimal("20")));
    }

    @Test
    void testValidateMinimumOrderValueRejectsBelowMinimum() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class,
                () -> service.validateMinimumOrderValue(1L, new BigDecimal("19.99")));
    }

    @Test
    void testValidateMinimumOrderValueRejectsMissingRestaurant() {
        assertThrows(IllegalArgumentException.class,
                () -> service.validateMinimumOrderValue(1L, BigDecimal.TEN));
    }

    @Test
    void testGetCustomerOrdersDelegatesToRepository() {
        List<Order> expected = List.of(order(100L, OrderStatus.PENDING, NOW));
        when(orders.findByCustomerId(5L)).thenReturn(expected);

        assertSame(expected, service.getCustomerOrders(5L));
        verify(orders).findByCustomerId(5L);
    }

    @Test
    void testGetRestaurantOrdersDelegatesToRepository() {
        List<Order> expected = List.of(order(100L, OrderStatus.PENDING, NOW));
        when(orders.findByRestaurantId(1L)).thenReturn(expected);

        assertSame(expected, service.getRestaurantOrders(1L));
        verify(orders).findByRestaurantId(1L);
    }


    @Test
    void testCancelOrderUpdatesPendingOrder() {
        when(orders.findById(100L)).thenReturn(Optional.of(order(100L, OrderStatus.PENDING, NOW)));
        when(orders.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED)).thenReturn(true);

        service.cancelOrder(100L, 5L);

        verify(orders).updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED);
    }

    @Test
    void testCancelOrderRejectsMissingOrder() {
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(100L, 5L));
    }

    @Test
    void testCancelOrderRejectsAnotherCustomer() {
        when(orders.findById(100L)).thenReturn(Optional.of(order(100L, OrderStatus.PENDING, NOW)));

        assertThrows(IllegalStateException.class, () -> service.cancelOrder(100L, 6L));
        verify(orders, never()).updateStatusIfCurrent(anyLong(), any(), any());
    }

    @Test
    void testCancelOrderRejectsConfirmedOrder() {
        when(orders.findById(100L)).thenReturn(Optional.of(order(100L, OrderStatus.CONFIRMED, NOW)));

        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(100L, 5L));
        verify(orders, never()).updateStatusIfCurrent(anyLong(), any(), any());
    }

    @Test
    void testCancelOrderRejectsConcurrentStatusChange() {
        when(orders.findById(100L)).thenReturn(Optional.of(order(100L, OrderStatus.PENDING, NOW)));
        when(orders.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(100L, 5L));
    }

    @Test
    void testCancelOrderTranslatesConcurrentModification() {
        when(orders.findById(100L)).thenReturn(Optional.of(order(100L, OrderStatus.PENDING, NOW)));
        var conflict = new ConcurrentModificationException("Already changed");
        when(orders.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED)).thenThrow(conflict);

        var error = assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(100L, 5L));

        assertEquals("Already changed", error.getMessage());
        assertSame(conflict, error.getCause());
    }


    @Test
    void testGetManagerOrdersRejectsNullManager() {
        assertThrows(IllegalArgumentException.class, () -> service.getManagerOrders(null, OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersRejectsInactiveManager() {
        assertThrows(IllegalArgumentException.class,
                () -> service.getManagerOrders(user(7L, User.Role.MANAGER, false), OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersRejectsCustomerRole() {
        assertThrows(IllegalArgumentException.class,
                () -> service.getManagerOrders(user(7L, User.Role.CUSTOMER, true), OrderStatus.PENDING));
        verifyNoInteractions(restaurants, orders);
    }

    @Test
    void testGetManagerOrdersRejectsUnlinkedManager() {
        assertThrows(IllegalArgumentException.class, () -> service.getManagerOrders(manager, OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersRejectsUnapprovedRestaurant() {
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(RestaurantStatus.PENDING, true, 10, "20")));

        assertThrows(IllegalArgumentException.class, () -> service.getManagerOrders(manager, OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersFiltersStatusAndSortsOldestFirstWithNullDatesLast() {
        arrangeManager();
        Order older = order(100L, OrderStatus.PENDING, NOW.minusSeconds(60));
        Order newer = order(101L, OrderStatus.PENDING, NOW);
        Order undated = order(102L, OrderStatus.PENDING, null);
        when(orders.findByRestaurantId(1L)).thenReturn(List.of(undated, newer,
                order(103L, OrderStatus.CONFIRMED, NOW), older));

        assertEquals(List.of(older, newer, undated), service.getManagerOrders(manager, OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersShowsPendingScheduledOrderWhenConfirmationOpens() {
        arrangeManager();
        Order open = scheduled(100L, OrderStatus.PENDING, NOW.plusSeconds(3600), NOW);
        Order hidden = scheduled(101L, OrderStatus.PENDING, NOW.plusSeconds(3600), NOW.plusSeconds(1));
        when(orders.findByRestaurantId(1L)).thenReturn(List.of(hidden, open));

        assertEquals(List.of(open), service.getManagerOrders(manager, OrderStatus.PENDING));
    }

    @Test
    void testGetManagerOrdersShowsConfirmedScheduledOrderWhenPreparationStarts() {
        arrangeManager();
        Order released = scheduled(100L, OrderStatus.CONFIRMED, NOW, NOW.minusSeconds(3600));
        Order hidden = scheduled(101L, OrderStatus.CONFIRMED, NOW.plusSeconds(1), NOW.minusSeconds(3600));
        when(orders.findByRestaurantId(1L)).thenReturn(List.of(hidden, released));

        assertEquals(List.of(released), service.getManagerOrders(manager, OrderStatus.CONFIRMED));
    }

    @Test
    void testGetUpcomingManagerOrdersFiltersAndSortsByRelease() {
        arrangeManager();
        Order earlier = scheduled(100L, OrderStatus.PENDING, NOW.plusSeconds(3600), NOW);
        Order later = scheduled(101L, OrderStatus.CONFIRMED, NOW.plusSeconds(7200), NOW);
        Order released = scheduled(102L, OrderStatus.CONFIRMED, NOW, NOW.minusSeconds(3600));
        Order cancelled = scheduled(103L, OrderStatus.CANCELLED, NOW.plusSeconds(3600), NOW);
        when(orders.findByRestaurantId(1L)).thenReturn(List.of(later, released, cancelled,
                order(104L, OrderStatus.PENDING, NOW), earlier));

        assertEquals(List.of(earlier, later), service.getUpcomingManagerOrders(manager));
    }

    @Test
    void testAdvanceManagerOrderConfirmsPendingOrder() {
        arrangeManagerOrder(order(100L, OrderStatus.PENDING, NOW));
        when(orders.updateStatusForManager(100L, 7L, OrderStatus.PENDING, OrderStatus.CONFIRMED)).thenReturn(true);

        service.advanceManagerOrder(100L, manager, OrderStatus.PENDING);

        verify(orders).updateStatusForManager(100L, 7L, OrderStatus.PENDING, OrderStatus.CONFIRMED);
    }

    @Test
    void testAdvanceManagerOrderMarksPreparedOrderReady() {
        arrangeManagerOrder(order(100L, OrderStatus.PREPARING, NOW));
        when(orders.updateStatusForManager(100L, 7L, OrderStatus.PREPARING, OrderStatus.READY)).thenReturn(true);

        service.advanceManagerOrder(100L, manager, OrderStatus.PREPARING);

        verify(orders).updateStatusForManager(100L, 7L, OrderStatus.PREPARING, OrderStatus.READY);
    }

    @Test
    void testAdvanceManagerOrderRejectsMissingOrder() {
        arrangeManager();

        assertThrows(IllegalArgumentException.class, () -> service.advanceManagerOrder(100L, manager, OrderStatus.PENDING));
    }

    @Test
    void testAdvanceManagerOrderRejectsAnotherRestaurant() {
        Order other = Order.create(100L, 5L, 2L, OrderStatus.PENDING, "al-jeser", 0, 0, BigDecimal.TEN, NOW, List.of());
        arrangeManagerOrder(other);

        assertThrows(IllegalArgumentException.class, () -> service.advanceManagerOrder(100L, manager, OrderStatus.PENDING));
        verify(orders, never()).updateStatusForManager(anyLong(), anyLong(), any(), any());
    }

    @Test
    void testAdvanceManagerOrderRejectsStaleExpectedStatus() {
        arrangeManagerOrder(order(100L, OrderStatus.CONFIRMED, NOW));

        assertThrows(IllegalArgumentException.class, () -> service.advanceManagerOrder(100L, manager, OrderStatus.PENDING));
    }

    @Test
    void testAdvanceManagerOrderRejectsDeliveryStage() {
        arrangeManagerOrder(order(100L, OrderStatus.READY, NOW));

        assertThrows(IllegalArgumentException.class, () -> service.advanceManagerOrder(100L, manager, OrderStatus.READY));
    }

    @Test
    void testAdvanceManagerOrderRejectsEarlyScheduledConfirmation() {
        arrangeManagerOrder(scheduled(100L, OrderStatus.PENDING, NOW.plusSeconds(7200), NOW.plusSeconds(3600)));

        var error = assertThrows(IllegalArgumentException.class,
                () -> service.advanceManagerOrder(100L, manager, OrderStatus.PENDING));

        assertEquals("Confirmation has not opened for this Scheduled order yet", error.getMessage());
        verify(orders, never()).updateStatusForManager(anyLong(), anyLong(), any(), any());
    }

    @Test
    void testAdvanceManagerOrderRejectsFailedConditionalUpdate() {
        arrangeManagerOrder(order(100L, OrderStatus.PENDING, NOW));
        when(orders.updateStatusForManager(100L, 7L, OrderStatus.PENDING, OrderStatus.CONFIRMED)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.advanceManagerOrder(100L, manager, OrderStatus.PENDING));
    }


    private void arrangeCatalog() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED, true, 10, "20")));
        when(menu.findById(10L)).thenReturn(Optional.of(menuItem(1L, true, true)));
        when(settings.getPricing()).thenReturn(pricing(false, true, false));
    }

    private void arrangeManager() {
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED, true, 10, "20")));
    }

    private void arrangeManagerOrder(Order order) {
        arrangeManager();
        when(orders.findById(100L)).thenReturn(Optional.of(order));
    }

    private Restaurant restaurant(RestaurantStatus status, boolean open, double radius, String minimum) {
        return new Restaurant(1L, 7L, "Pizza360", "Al-bayader", "Nablus", 0, 0, status,
                null, null, open, radius, new BigDecimal(minimum), NOW);
    }

    private MenuItem menuItem(Long restaurantId, boolean available, boolean active) {
        return new MenuItem(10L, restaurantId, "Pizza", "Vegetables Pizza", BigDecimal.TEN,
                null, available, active, NOW);
    }

    private PricingSettings pricing(boolean peak, boolean express, boolean freeDelivery) {
        return new PricingSettings(new BigDecimal("5"), new BigDecimal("2"), peak,
                LocalTime.of(11, 0), LocalTime.of(13, 0), new BigDecimal("2"),
                express, new BigDecimal("3"), freeDelivery, new BigDecimal("50"), 4);
    }

    private User user(Long id, User.Role role, boolean active) {
        return new User(id, "amana@example.test", "unused", "Amana", "123456789", role, active, NOW);
    }

    private Order order(Long id, OrderStatus status, Instant created) {
        return Order.create(id, 5L, 1L, status, "Al-mahatta", 0, 0, BigDecimal.TEN, created, List.of());
    }

    private Order scheduled(Long id, OrderStatus status, Instant release, Instant confirmation) {
        var bill = new OrderPriceBreakdown(BigDecimal.TEN, BigDecimal.ZERO, 0.0);
        return Order.restore(id, 5L, 1L, status, "Al-athaar", 0, 0, bill, NOW, List.of(), null,
                OrderType.SCHEDULED, release.plusSeconds(1800), release, null, confirmation);
    }

    @Test
    void testCheckoutFacadePreservesQuoteAndPlacementContract() {
        arrangeCatalog();
        when(orders.save(any())).thenAnswer(call -> call.getArgument(0));
        var items = List.of(new OrderItemRequest(10L, 2));
        var request = new OrderPlacementRequest(1L, "Al-jeser", 0, 0, items, OrderType.STANDARD, null, null, null);
        var quote = service.quoteOrder(request);
        assertEquals(quote, service.quoteOrder(1L, 0, 0, items));
        assertTrue(quote.sameBill(service.quoteOrder(1L, 0, 0, items, OrderType.STANDARD, null)));
        assertTrue(quote.sameBill(service.placeOrder(5L, request).getPricing()));
        assertTrue(quote.sameBill(service.placeOrder(5L, 1L, "Al-wad", 0, 0, items).getPricing()));
        assertTrue(quote.sameBill(service.placeOrder(5L, 1L, "Al-mahatta", 0, 0, items, OrderType.STANDARD, null, quote).getPricing()));
        assertSame(time, service.getTime());
        assertEquals(time.now(), service.resolveScheduledTime(LocalDateTime.ofInstant(time.now(), time.zone())));
        service.setDeliveryPricingStrategy(distance -> BigDecimal.ONE);
        assertEquals(BigDecimal.ONE, service.calculateDeliveryFee(0));
        service.setDiscountStrategy((subtotal, fee) -> BigDecimal.ZERO);
        assertEquals(BigDecimal.ZERO, service.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE));
        assertSame(settings.getPricing(), service.getPricingSettings());
        assertNotNull(service.price(1L, BigDecimal.TEN, 0, OrderType.STANDARD, null));
    }

}

