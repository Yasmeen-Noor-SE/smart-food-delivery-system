package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderPlacementServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-05T12:20:00+02:00");
    private OrderRepository orders;
    private RestaurantRepository restaurants;
    private MenuItemRepository menu;
    private SettingsRepository settings;
    private PromotionService promotions;
    private ApplicationTime time;
    private OrderPlacementService service;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepository.class);
        restaurants = mock(RestaurantRepository.class);
        menu = mock(MenuItemRepository.class);
        settings = mock(SettingsRepository.class);
        promotions = mock(PromotionService.class);
        time = new ApplicationTime(Clock.fixed(NOW, ZoneOffset.UTC), ZoneOffset.UTC);
        service = new OrderPlacementService(orders, restaurants, menu, settings, promotions, time);
    }

    @Test
    void testPlaceOrderSavesPendingOrderWithTrimmedAddressAndItems() {
        arrangeCatalog();
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        Order result = service.placeOrder(5L, 1L, "  Al-mreej  ", 0, 0, items());

        assertAll(
                () -> assertNull(result.getId()),
                () -> assertEquals(5L, result.getCustomerId()),
                () -> assertEquals(1L, result.getRestaurantId()),
                () -> assertEquals(OrderStatus.PENDING, result.getStatus()),
                () -> assertEquals(OrderType.STANDARD, result.getType()),
                () -> assertEquals("Al-mreej", result.getDeliveryAddress()),
                () -> assertEquals(new BigDecimal("25.00"), result.getTotalAmount()),
                () -> assertEquals(1, result.getItems().size()),
                () -> assertEquals(10L, result.getItems().get(0).getMenuItemId()),
                () -> assertEquals("Chicken shawarma", result.getItems().get(0).getItemName()),
                () -> assertEquals(2, result.getItems().get(0).getQuantity()));
        verify(orders).save(result);
    }

    @Test
    void testPlaceExpressOrderPreservesTypeAndSurcharge() {
        arrangeCatalog();
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        Order result = service.placeOrder(5L, 1L, "Faisal Street", 0, 0, items(), OrderType.EXPRESS, null, null);

        assertEquals(OrderType.EXPRESS, result.getType());
        assertEquals(new BigDecimal("3.00"), result.getPricing().expressSurcharge());
        assertEquals(new BigDecimal("28.00"), result.getTotalAmount());
    }

    @Test
    void testPlaceOrderRejectsChangedQuoteWithoutSaving() {
        arrangeCatalog();
        OrderPriceBreakdown stale = new OrderPriceBreakdown(new BigDecimal("19"), BigDecimal.ZERO, 0.0);

        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(5L, request(OrderType.STANDARD, null, stale)));

        verifyNoInteractions(orders);
    }

    @Test
    void testPlaceOrderTranslatesConcurrentChangeAndPreservesCause() {
        arrangeCatalog();
        var conflict = new ConcurrentModificationException("Menu price changed");
        when(orders.save(any(Order.class))).thenThrow(conflict);

        var error = assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(5L, request(OrderType.STANDARD, null, null)));

        assertEquals("Menu price changed", error.getMessage());
        assertSame(conflict, error.getCause());
    }

    @Test
    void testPlaceOrderRejectsMissingCustomer() {
        assertInvalidPlacement(null, 1L, "Faisal Street");
    }

    @Test
    void testPlaceOrderRejectsNonpositiveRestaurant() {
        assertInvalidPlacement(5L, 0L, "Faisal Street");
    }

    @Test
    void testPlaceOrderRejectsBlankAddress() {
        assertInvalidPlacement(5L, 1L, "  ");
    }

    @Test
    void testQuoteOrderRejectsNonfiniteLatitude() {
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, Double.NaN, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsLongitudeOutsideRange() {
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 180.01, items()));
    }

    @Test
    void testQuoteOrderRejectsEmptyItems() {
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, List.of()));
    }

    @Test
    void testQuoteOrderRejectsMissingRestaurant() {
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsUnapprovedRestaurant() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.PENDING, true, 10, "20")));

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
        verifyNoInteractions(menu);
    }

    @Test
    void testQuoteOrderRejectsClosedRestaurant() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED, false, 10, "20")));

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsAddressOutsideDeliveryZone() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 1, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsMissingMenuItemId() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(1L, 0, 0, List.of(new OrderItemRequest(null, 1))));
    }

    @Test
    void testQuoteOrderRejectsZeroQuantity() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(1L, 0, 0, List.of(new OrderItemRequest(10L, 0))));
    }

    @Test
    void testQuoteOrderRejectsCombinedQuantityOverflow() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0,
                List.of(new OrderItemRequest(10L, Integer.MAX_VALUE), new OrderItemRequest(10L, 1))));
    }

    @Test
    void testQuoteOrderRejectsMissingMenuItem() {
        arrangeCatalog();
        when(menu.findById(10L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsItemFromAnotherRestaurant() {
        arrangeCatalog();
        when(menu.findById(10L)).thenReturn(Optional.of(menuItem(2L, true, true)));

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsUnavailableItem() {
        arrangeCatalog();
        when(menu.findById(10L)).thenReturn(Optional.of(menuItem(1L, false, true)));

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsInactiveItem() {
        arrangeCatalog();
        when(menu.findById(10L)).thenReturn(Optional.of(menuItem(1L, true, false)));

        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, items()));
    }

    @Test
    void testQuoteOrderRejectsSubtotalBelowMinimum() {
        arrangeCatalog();

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(1L, 0, 0, List.of(new OrderItemRequest(10L, 1))));
    }

    @Test
    void testPlaceScheduledOrderCalculatesPreparationAndConfirmationTimes() {
        arrangeCatalog();
        when(settings.getFulfillment()).thenReturn(new FulfillmentSettings(30, 120, 1));
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        Order result = service.placeOrder(5L, request(OrderType.SCHEDULED, NOW.plusSeconds(10800), null));

        assertAll(
                () -> assertEquals(OrderType.SCHEDULED, result.getType()),
                () -> assertEquals(NOW.plusSeconds(9000), result.getPreparationReleaseAt()),
                () -> assertEquals(NOW.plusSeconds(3600), result.getConfirmationOpenAt()),
                () -> assertEquals(OrderType.STANDARD, result.getPricing().deliveryType()));
    }

    @Test
    void testQuoteScheduledOrderRejectsDeliveryTimeAtPresent() {
        when(settings.getFulfillment()).thenReturn(new FulfillmentSettings(30, 120, 1));

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(request(OrderType.SCHEDULED, NOW, null)));
        verifyNoInteractions(restaurants, orders);
    }

    @Test
    void testQuoteScheduledOrderRejectsInsufficientPreparationNotice() {
        when(settings.getFulfillment()).thenReturn(new FulfillmentSettings(30, 120, 1));

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(request(OrderType.SCHEDULED, NOW.plusSeconds(1799), null)));
    }

    @Test
    void testResolveScheduledTimeUsesConfiguredZone() {
        service = serviceInZone("Asia/Tokyo");

        assertEquals(Instant.parse("2026-11-05T05:35:00Z"),
                service.resolveScheduledTime(LocalDateTime.parse("2026-11-05T14:35:00")));
    }

    @Test
    void testResolveScheduledTimeRejectsClockChangeGap() {
        service = serviceInZone("Europe/Berlin");

        assertThrows(IllegalArgumentException.class,
                () -> service.resolveScheduledTime(LocalDateTime.parse("2026-03-29T02:30:00")));
    }

    @Test
    void testResolveScheduledTimeRejectsClockChangeOverlap() {
        service = serviceInZone("Europe/Berlin");

        assertThrows(IllegalArgumentException.class,
                () -> service.resolveScheduledTime(LocalDateTime.parse("2026-10-25T02:30:00")));
    }

    @Test
    void testQuoteOrderWithLegacyPricingUsesInjectedStrategy() {
        arrangeCatalog();
        service = new OrderPlacementService(orders, restaurants, menu, distance -> new BigDecimal("7.00"));

        assertEquals(new BigDecimal("27.00"), service.quoteOrder(1L, 0, 0, items()).totalAmount());
        verifyNoInteractions(settings, promotions);
    }

    @Test
    void testLegacyPricingRejectsExpress() {
        arrangeCatalog();
        service = new OrderPlacementService(orders, restaurants, menu, distance -> BigDecimal.ONE);

        assertThrows(IllegalArgumentException.class,
                () -> service.quoteOrder(1L, 0, 0, items(), OrderType.EXPRESS, null));
    }

    @Test
    void testOrderItemsCopiesCartIdsAndQuantities() {
        Cart cart = new Cart();
        cart.addItem(menuItem(1L, true, true), 3);

        List<OrderItemRequest> result = OrderPlacementService.orderItems(cart);

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getMenuItemId());
        assertEquals(3, result.get(0).getQuantity());
    }

    private void arrangeCatalog() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(RestaurantStatus.APPROVED, true, 10, "20")));
        when(menu.findById(10L)).thenReturn(Optional.of(menuItem(1L, true, true)));
        when(settings.getPricing()).thenReturn(pricing(false, true, false));
    }

    private void assertInvalidPlacement(Long customer, Long restaurant, String address) {
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, restaurant, address, 0, 0, items()));
        verifyNoInteractions(orders, restaurants, menu);
    }

    private List<OrderItemRequest> items() {
        return List.of(new OrderItemRequest(10L, 2));
    }

    private OrderPlacementRequest request(OrderType type, Instant scheduledFor, OrderPriceBreakdown quote) {
        return new OrderPlacementRequest(1L, "Faisal Street", 0, 0, items(), type, scheduledFor, null, quote);
    }

    private Restaurant restaurant(RestaurantStatus status, boolean open, double radius, String minimum) {
        return new Restaurant(1L, 7L, "Shawarma King", "Rafeedia", "Nablus", 0, 0, status,
                null, null, open, radius, new BigDecimal(minimum), NOW);
    }

    private MenuItem menuItem(Long restaurantId, boolean available, boolean active) {
        return new MenuItem(10L, restaurantId, "Chicken shawarma", "Grilled chicken shawarma wrap", BigDecimal.TEN,
                null, available, active, NOW);
    }

    private PricingSettings pricing(boolean peak, boolean express, boolean freeDelivery) {
        return new PricingSettings(new BigDecimal("5"), new BigDecimal("2"), peak,
                LocalTime.of(11, 0), LocalTime.of(13, 0), new BigDecimal("2"),
                express, new BigDecimal("3"), freeDelivery, new BigDecimal("50"), 4);
    }

    private OrderPlacementService serviceInZone(String zone) {
        var localTime = new ApplicationTime(Clock.fixed(NOW, ZoneOffset.UTC), ZoneId.of(zone));
        return new OrderPlacementService(orders, restaurants, menu, settings, promotions, localTime);
    }

    @Test
    void testMissingCheckoutFieldsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(5L, null, "Faisal Street", 0, 0, items()));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(0L, 1L, "Faisal Street", 0, 0, items()));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(5L, 1L, null, 0, 0, items()));
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 0, Double.NaN, items()));
        assertThrows(IllegalArgumentException.class, () -> service.quoteOrder(1L, 91, 0, items()));
        verifyNoInteractions(orders);
    }

}
