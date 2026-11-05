package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown.PricingRevision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderPlacementChecksTest {
    private static final Instant CREATED = Instant.parse("2026-11-05T13:10:00+02:00");
    private Connection connection;
    private OrderPlacementChecks checks;
    private PreparedStatement catalogLookup;
    private ResultSet restaurantRows;
    private ResultSet catalogItems;

    @BeforeEach
    void setUp() {
        connection = mock(Connection.class);
        checks = new OrderPlacementChecks();
    }

    @Test
    void testValidateRejectsRestaurantNoLongerApproved() throws SQLException {
        ResultSet restaurant = arrangeCatalog();
        when(restaurant.getString("status")).thenReturn("REJECTED");

        assertCatalogConflict("This restaurant is no longer accepting orders. Your basket has been kept.");
    }

    @Test
    void testValidateRejectsClosedRestaurant() throws SQLException {
        ResultSet restaurant = arrangeCatalog();
        when(restaurant.getBoolean("is_open")).thenReturn(false);

        assertCatalogConflict("This restaurant is no longer accepting orders. Your basket has been kept.");
    }

    @Test
    void testValidateRejectsChangedDeliveryZone() throws SQLException {
        ResultSet restaurant = arrangeCatalog();
        when(restaurant.getDouble("latitude")).thenReturn(1.0);

        assertCatalogConflict("The delivery zone changed. Please review your delivery location.");
    }

    @Test
    void testValidateAcceptsExactZoneAndMinimumBoundaries() throws SQLException {
        arrangeCatalog();
        ResultSet restaurant = restaurantRows;
        when(restaurant.getDouble("delivery_zone_radius_km")).thenReturn(0.0);
        when(restaurant.getBigDecimal("minimum_order_value")).thenReturn(new BigDecimal("20"));

        validate(newOrder(bill(null, null), OrderType.STANDARD, items()));
    }

    @Test
    void testValidateRejectsIncreasedMinimum() throws SQLException {
        ResultSet restaurant = arrangeCatalog();
        when(restaurant.getBigDecimal("minimum_order_value")).thenReturn(new BigDecimal("20.01"));

        assertCatalogConflict("The minimum order value changed. Please review your basket.");
    }

    @Test
    void testValidateRejectsNonpositiveItemQuantity() throws SQLException {
        arrangeCatalog();
        Order invalid = newOrder(bill(null, null), OrderType.STANDARD,
                List.of(new OrderItem(10L, "Meat shawarma", BigDecimal.TEN, 0)));

        var error = assertThrows(IllegalArgumentException.class, () -> validate(invalid));

        assertEquals("Item quantity must be greater than zero", error.getMessage());
        verify(connection, never()).commit();
    }

    @Test
    void testValidateRejectsMissingMenuItem() throws SQLException {
        arrangeCatalog();
        when(catalogItems.next()).thenReturn(false);

        assertCatalogConflict("A menu item is no longer available. Refresh the menu and review your basket.");
    }

    @Test
    void testValidateRejectsUnavailableMenuItem() throws SQLException {
        arrangeCatalog();
        when(catalogItems.getBoolean("is_available")).thenReturn(false);

        assertCatalogConflict("A menu item is no longer available. Refresh the menu and review your basket.");
    }

    @Test
    void testValidateRejectsInactiveMenuItem() throws SQLException {
        arrangeCatalog();
        when(catalogItems.getBoolean("is_active")).thenReturn(false);

        assertCatalogConflict("A menu item is no longer available. Refresh the menu and review your basket.");
    }

    @Test
    void testValidateRejectsChangedMenuPrice() throws SQLException {
        arrangeCatalog();
        when(catalogItems.getBigDecimal("price")).thenReturn(new BigDecimal("11"));

        assertCatalogConflict("A menu price changed. Please review the updated total before ordering.");
    }

    @Test
    void testValidateAcceptsEqualMenuPriceWithDifferentScale() throws SQLException {
        arrangeCatalog();
        when(catalogItems.getBigDecimal("price")).thenReturn(new BigDecimal("10.00"));

        validate(newOrder(bill(null, null), OrderType.STANDARD, items()));
    }

    @Test
    void testValidateAcceptsMatchingSettingsRevisionWithoutPromotion() throws SQLException {
        arrangeCatalog();
        query("SELECT version FROM pricing_settings", versionRows(4));

        validate(newOrder(bill(null, new PricingRevision(4, null, null)), OrderType.STANDARD, items()));

        verify(connection, never()).prepareStatement(startsWith("SELECT version FROM promotions"));
    }

    @Test
    void testValidateRejectsMissingPricingSettings() throws SQLException {
        ResultSet rows = versionRows(4);
        when(rows.next()).thenReturn(false);
        query("SELECT version FROM pricing_settings", rows);

        assertRevisionConflict(new PricingRevision(4, null, null));
    }

    @Test
    void testValidateRejectsStalePricingSettingsVersion() throws SQLException {
        query("SELECT version FROM pricing_settings", versionRows(5));

        assertRevisionConflict(new PricingRevision(4, null, null));
    }

    @Test
    void testValidateValidatesPromotionIdentityAndVersion() throws SQLException {
        arrangeCatalog();
        query("SELECT version FROM pricing_settings", versionRows(4));
        PreparedStatement promotion = query("SELECT version FROM promotions", versionRows(2));

        validate(newOrder(bill(null, new PricingRevision(4, 8L, 2L)), OrderType.STANDARD, items()));

        verify(promotion).setLong(1, 8L);
        verify(promotion).setLong(2, 1L);
        verify(promotion).setString(3, "SAVE10");
    }

    @Test
    void testValidateRejectsMissingPromotion() throws SQLException {
        query("SELECT version FROM pricing_settings", versionRows(4));
        ResultSet rows = versionRows(2);
        when(rows.next()).thenReturn(false);
        query("SELECT version FROM promotions", rows);

        assertRevisionConflict(new PricingRevision(4, 8L, 2L));
    }

    @Test
    void testValidateRejectsStalePromotionVersion() throws SQLException {
        query("SELECT version FROM pricing_settings", versionRows(4));
        query("SELECT version FROM promotions", versionRows(3));

        assertRevisionConflict(new PricingRevision(4, 8L, 2L));
    }

    private PreparedStatement query(String sqlPrefix, ResultSet rows) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(sqlPrefix))).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        return statement;
    }

    private ResultSet arrangeCatalog() throws SQLException {
        ResultSet restaurant = mock(ResultSet.class);
        when(restaurant.next()).thenReturn(true);
        when(restaurant.getString("status")).thenReturn("APPROVED");
        when(restaurant.getBoolean("is_open")).thenReturn(true);
        when(restaurant.getDouble("delivery_zone_radius_km")).thenReturn(10.0);
        when(restaurant.getBigDecimal("minimum_order_value")).thenReturn(new BigDecimal("20"));
        restaurantRows = restaurant;
        query("SELECT status,is_open", restaurant);
        ResultSet item = mock(ResultSet.class);
        when(item.next()).thenReturn(true);
        when(item.getBoolean("is_available")).thenReturn(true);
        when(item.getBoolean("is_active")).thenReturn(true);
        when(item.getBigDecimal("price")).thenReturn(BigDecimal.TEN);
        catalogItems = item;
        catalogLookup = query("SELECT price,is_available,is_active FROM menu_items", item);
        return restaurant;
    }

    private ResultSet versionRows(long version) throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(true);
        when(rows.getLong("version")).thenReturn(version);
        return rows;
    }

    private void assertCatalogConflict(String message) throws SQLException {
        var error = assertThrows(ConcurrentModificationException.class,
                () -> validate(newOrder(bill(null, null), OrderType.STANDARD, items())));
        assertEquals(message, error.getMessage());
        verify(connection, never()).commit();
        verify(connection, never()).prepareStatement(startsWith("INSERT INTO"));
    }

    private void assertRevisionConflict(PricingRevision revision) throws SQLException {
        var error = assertThrows(ConcurrentModificationException.class,
                () -> validate(newOrder(bill(null, revision), OrderType.STANDARD, items())));
        assertEquals("Pricing or promotion changed while placing your order. Review the updated bill and try again.", error.getMessage());
        verify(connection, never()).commit();
        verify(connection, never()).prepareStatement(startsWith("INSERT INTO"));
    }

    private OrderPriceBreakdown bill(Double distance, PricingRevision revision) {
        String code = revision != null && revision.promotionId() != null ? "SAVE10" : null;
        return new OrderPriceBreakdown(new BigDecimal("20"), new BigDecimal("5"), distance,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                OrderType.STANDARD, code, true, null, revision);
    }

    private List<OrderItem> items() {
        return List.of(new OrderItem(10L, "Meat shawarma", BigDecimal.TEN, 2));
    }

    private Order newOrder(OrderPriceBreakdown pricing, OrderType type, List<OrderItem> items) {
        boolean scheduled = type == OrderType.SCHEDULED;
        return Order.restore(null, 5L, 1L, OrderStatus.PENDING, "Faisal Street", 0, 0, pricing,
                null, items, null, type, scheduled ? CREATED.plusSeconds(7200) : null,
                scheduled ? CREATED.plusSeconds(5400) : null, null,
                scheduled ? CREATED.plusSeconds(1800) : null);
    }

    private void validate(Order order) throws SQLException {
        checks.validate(connection, order);
    }
}
