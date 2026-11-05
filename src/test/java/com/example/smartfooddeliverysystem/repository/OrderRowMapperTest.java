package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderRowMapperTest {
    private static final Instant CREATED=Instant.parse("2026-11-05T12:00:00Z");
    private final OrderRowMapper mapper=new OrderRowMapper();
    @Test
    void testFindByIdRejectsStoredTotalThatDisagreesWithBill() throws SQLException {
        ResultSet rows = orderRows();
        when(rows.getBigDecimal("total_amount")).thenReturn(new BigDecimal("26"));

        var error = assertThrows(SQLException.class, () -> mapper.mapOrder(rows, List.of()));

        assertEquals("Stored order total does not match its price breakdown", error.getMessage());
    }
    @Test
    void testFindByIdAcceptsNullableDriverDistanceAndDates() throws SQLException {
        ResultSet rows = orderRows();
        when(rows.getObject("driver_id")).thenReturn(null);
        when(rows.getObject("delivery_distance_km")).thenReturn(null);
        when(rows.getObject("assigned_trip_distance_km")).thenReturn(null);
        when(rows.getTimestamp(eq("created_at"), any(Calendar.class))).thenReturn(null);

        Order found = mapper.mapOrder(rows, List.of());

        assertNull(found.getDriverId());
        assertNull(found.getDeliveryDistanceKm());
        assertNull(found.getAssignedTripDistanceKm());
        assertNull(found.getCreatedAt());
        assertNull(found.getScheduledFor());
    }
    @Test
    void testFindByIdMapsExpressDiscountsAndSurcharges() throws SQLException {
        ResultSet rows = orderRows();
        when(rows.getString("order_type")).thenReturn("EXPRESS");
        when(rows.getString("delivery_type")).thenReturn("EXPRESS");
        when(rows.getString("promo_code")).thenReturn("SAVE10");
        when(rows.getBigDecimal("food_discount")).thenReturn(new BigDecimal("2"));
        when(rows.getBigDecimal("free_delivery_saving")).thenReturn(new BigDecimal("5"));
        when(rows.getBigDecimal("peak_surcharge")).thenReturn(new BigDecimal("1"));
        when(rows.getBigDecimal("express_surcharge")).thenReturn(new BigDecimal("3"));
        when(rows.getBigDecimal("total_amount")).thenReturn(new BigDecimal("22"));

        Order found = mapper.mapOrder(rows, List.of());

        assertEquals(OrderType.EXPRESS, found.getType());
        assertEquals("SAVE10", found.getPricing().promoCode());
        assertEquals(new BigDecimal("2.00"), found.getPricing().foodDiscount());
        assertEquals(new BigDecimal("5.00"), found.getPricing().freeDeliverySaving());
        assertEquals(new BigDecimal("1.00"), found.getPricing().peakSurcharge());
        assertEquals(new BigDecimal("3.00"), found.getPricing().expressSurcharge());
    }
    @Test
    void testFindByIdMapsScheduledTimes() throws SQLException {
        ResultSet rows = orderRows();
        when(rows.getString("order_type")).thenReturn("SCHEDULED");
        when(rows.getTimestamp(eq("scheduled_for"), any(Calendar.class))).thenReturn(Timestamp.from(CREATED.plusSeconds(7200)));
        when(rows.getTimestamp(eq("preparation_release_at"), any(Calendar.class))).thenReturn(Timestamp.from(CREATED.plusSeconds(5400)));
        when(rows.getTimestamp(eq("confirmation_open_at"), any(Calendar.class))).thenReturn(Timestamp.from(CREATED.plusSeconds(1800)));

        Order found = mapper.mapOrder(rows, List.of());

        assertEquals(OrderType.SCHEDULED, found.getType());
        assertEquals(CREATED.plusSeconds(7200), found.getScheduledFor());
        assertEquals(CREATED.plusSeconds(5400), found.getPreparationReleaseAt());
        assertEquals(CREATED.plusSeconds(1800), found.getConfirmationOpenAt());
    }
    private ResultSet orderRows() throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(true, false);
        when(rows.getLong("id")).thenReturn(100L);
        when(rows.getLong("customer_id")).thenReturn(5L);
        when(rows.getLong("restaurant_id")).thenReturn(1L);
        when(rows.getString("status")).thenReturn("PENDING");
        when(rows.getString("delivery_address")).thenReturn("al-jeser");
        when(rows.getDouble("delivery_latitude")).thenReturn(12.5);
        when(rows.getDouble("delivery_longitude")).thenReturn(35.5);
        when(rows.getBigDecimal("food_subtotal")).thenReturn(new BigDecimal("20"));
        when(rows.getBigDecimal("delivery_fee")).thenReturn(new BigDecimal("5"));
        when(rows.getBigDecimal("food_discount")).thenReturn(BigDecimal.ZERO);
        when(rows.getBigDecimal("free_delivery_saving")).thenReturn(BigDecimal.ZERO);
        when(rows.getBigDecimal("peak_surcharge")).thenReturn(BigDecimal.ZERO);
        when(rows.getBigDecimal("express_surcharge")).thenReturn(BigDecimal.ZERO);
        when(rows.getBigDecimal("total_amount")).thenReturn(new BigDecimal("25"));
        when(rows.getString("delivery_type")).thenReturn("STANDARD");
        when(rows.getString("order_type")).thenReturn("STANDARD");
        when(rows.getObject("driver_id")).thenReturn(9L);
        when(rows.getObject("delivery_distance_km")).thenReturn(3.0);
        when(rows.getObject("assigned_trip_distance_km")).thenReturn(4.5);
        when(rows.getTimestamp(eq("created_at"), any(Calendar.class))).thenReturn(Timestamp.from(CREATED));
        return rows;
    }
    private ResultSet itemRows() throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(true, false);
        when(rows.getLong("id")).thenReturn(200L);
        when(rows.getLong("order_id")).thenReturn(100L);
        when(rows.getLong("menu_item_id")).thenReturn(10L);
        when(rows.getString("item_name")).thenReturn("Falafel");
        when(rows.getBigDecimal("unit_price")).thenReturn(BigDecimal.TEN);
        when(rows.getInt("quantity")).thenReturn(2);
        return rows;
    }
    @Test
    void testMapItemPreservesSavedSnapshot() throws SQLException {
        OrderItem item=mapper.mapItem(itemRows());
        assertEquals(200L,item.getId());
        assertEquals(100L,item.getOrderId());
        assertEquals(10L,item.getMenuItemId());
        assertEquals("Falafel",item.getItemName());
        assertEquals(BigDecimal.TEN,item.getUnitPrice());
        assertEquals(2,item.getQuantity());
    }
}
