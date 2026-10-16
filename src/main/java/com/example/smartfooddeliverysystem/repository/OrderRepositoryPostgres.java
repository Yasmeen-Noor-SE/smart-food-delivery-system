package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.JdbcTimestamps;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.repository.connection.JdbcTransactions;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import javax.sql.DataSource;
import java.util.Objects;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderRepositoryPostgres implements OrderRepository {
    private final DataSource source;
    private final OrderEventPublisher events;

    public OrderRepositoryPostgres() { source = null; events = OrderEventPublisher.customerNotifications(); }
    public OrderRepositoryPostgres(DataSource source) { this(source, OrderEventPublisher.customerNotifications()); }
    public OrderRepositoryPostgres(DataSource source, OrderEventPublisher events) {
        this.source = Objects.requireNonNull(source);
        this.events = Objects.requireNonNull(events);
    }
    private DataSource source() { return source == null ? DatabaseConnectionManager.getDataSource() : source; }

    @FunctionalInterface
    private interface StatementBinder { void bind(PreparedStatement statement) throws SQLException; }

    private boolean updateAndNotify(String sql, Long orderId, OrderStatus next, StatementBinder binder) {
        return JdbcTransactions.execute(source(), "Failed to change order status", connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                binder.bind(statement);
                if (statement.executeUpdate() != 1) return false;
            }
            if(next==OrderStatus.CANCELLED)PaymentRepositoryPostgres.cancelForOrder(connection,orderId);
            events.publish(connection, OrderEvent.statusChanged(orderId, next));
            return true;
        });
    }

    @Override
    public boolean updateStatusIfCurrent(Long orderId, OrderStatus expected, OrderStatus next) {
        requirePreparationOrCancellation(expected, next);
        String sql = "UPDATE orders SET status = ?, ready_at=CASE WHEN ?='READY' THEN CURRENT_TIMESTAMP ELSE ready_at END WHERE id = ? AND status = ? AND status <> ? AND (?='CANCELLED' OR CASE WHEN ?='CONFIRMED' THEN confirmation_open_at ELSE preparation_release_at END IS NULL OR CASE WHEN ?='CONFIRMED' THEN confirmation_open_at ELSE preparation_release_at END<=CURRENT_TIMESTAMP)";
        return updateAndNotify(sql, orderId, next, stmt -> {
            stmt.setString(1, next.name());
            stmt.setString(2,next.name());
            stmt.setLong(3, orderId);
            stmt.setString(4, expected.name());
            stmt.setString(5, next.name());
            stmt.setString(6,next.name());stmt.setString(7,next.name());stmt.setString(8,next.name());
        });
    }

    @Override
    public boolean updateStatusForManager(Long orderId, Long managerId, OrderStatus expected, OrderStatus next) {
        if (expected == null || !expected.hasManagerAction() || next != expected.nextManagerStatus()) {
            throw new IllegalArgumentException("Managers must advance one preparation stage at a time");
        }
        String sql = "UPDATE orders o SET status = ?, ready_at=CASE WHEN ?='READY' THEN CURRENT_TIMESTAMP ELSE ready_at END WHERE o.id = ? AND o.status = ? "
                + "AND EXISTS (SELECT 1 FROM restaurants r WHERE r.id = o.restaurant_id AND r.manager_id = ?) AND o.status <> ? AND (CASE WHEN ?='CONFIRMED' THEN o.confirmation_open_at ELSE o.preparation_release_at END IS NULL OR CASE WHEN ?='CONFIRMED' THEN o.confirmation_open_at ELSE o.preparation_release_at END<=CURRENT_TIMESTAMP)";
        return updateAndNotify(sql, orderId, next, stmt -> {
            stmt.setString(1, next.name());
            stmt.setString(2,next.name());
            stmt.setLong(3, orderId);
            stmt.setString(4, expected.name());
            stmt.setLong(5, managerId);
            stmt.setString(6, next.name());stmt.setString(7,next.name());stmt.setString(8,next.name());
        });
    }

    @Override
    public Order save(Order order) {
        if (order == null || order.getId() != null || order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalArgumentException("Only new Pending orders can be saved");
        }
        String insertOrderSql = "INSERT INTO orders " +
                "(customer_id, restaurant_id, status, delivery_address, delivery_latitude, delivery_longitude, total_amount, food_subtotal, delivery_fee, delivery_distance_km,food_discount,free_delivery_saving,peak_surcharge,express_surcharge,delivery_type,promo_code,order_type,scheduled_for,preparation_release_at,confirmation_open_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id, created_at";

        String insertItemSql = "INSERT INTO order_items " +
                "(order_id, menu_item_id, item_name, unit_price, quantity) " +
                "VALUES (?, ?, ?, ?, ?) RETURNING id";

        return JdbcTransactions.execute(source(), "Failed to save order", conn -> {
            Long orderId;
            Instant createdAt;

            try (PreparedStatement stmt = conn.prepareStatement(insertOrderSql)) {
                stmt.setLong(1, order.getCustomerId());
                stmt.setLong(2, order.getRestaurantId());
                stmt.setString(3, order.getStatus().name());
                stmt.setString(4, order.getDeliveryAddress());
                stmt.setDouble(5, order.getDeliveryLatitude());
                stmt.setDouble(6, order.getDeliveryLongitude());
                stmt.setBigDecimal(7, order.getTotalAmount());
                stmt.setBigDecimal(8, order.getFoodSubtotal());
                stmt.setBigDecimal(9, order.getDeliveryFee());
                if (order.getDeliveryDistanceKm() == null) stmt.setNull(10, java.sql.Types.DOUBLE);
                else stmt.setDouble(10, order.getDeliveryDistanceKm());
                OrderPriceBreakdown pricing=order.getPricing();
                stmt.setBigDecimal(11,pricing.foodDiscount());stmt.setBigDecimal(12,pricing.freeDeliverySaving());
                stmt.setBigDecimal(13,pricing.peakSurcharge());stmt.setBigDecimal(14,pricing.expressSurcharge());
                stmt.setString(15,pricing.deliveryType().name());stmt.setString(16,pricing.promoCode());
                stmt.setString(17,order.getType().name());
                if(order.getScheduledFor()==null)stmt.setNull(18,java.sql.Types.TIMESTAMP_WITH_TIMEZONE);else stmt.setObject(18,order.getScheduledFor().atOffset(java.time.ZoneOffset.UTC));
                if(order.getPreparationReleaseAt()==null)stmt.setNull(19,java.sql.Types.TIMESTAMP_WITH_TIMEZONE);else stmt.setObject(19,order.getPreparationReleaseAt().atOffset(java.time.ZoneOffset.UTC));

                if(order.getConfirmationOpenAt()==null)stmt.setNull(20,java.sql.Types.TIMESTAMP_WITH_TIMEZONE);else stmt.setObject(20,order.getConfirmationOpenAt().atOffset(java.time.ZoneOffset.UTC));
                try (ResultSet rs = stmt.executeQuery()) {
                    rs.next();
                    orderId = rs.getLong("id");
                    createdAt = JdbcTimestamps.readInstant(rs, "created_at");
                }
            }

            List<OrderItem> savedItems = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(insertItemSql)) {
                for (OrderItem item : order.getItems()) {
                    stmt.setLong(1, orderId);
                    stmt.setLong(2, item.getMenuItemId());
                    stmt.setString(3, item.getItemName());
                    stmt.setBigDecimal(4, item.getUnitPrice());
                    stmt.setInt(5, item.getQuantity());

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();
                        Long itemId = rs.getLong("id");
                        savedItems.add(new OrderItem(itemId, orderId, item.getMenuItemId(), item.getItemName(), item.getUnitPrice(), item.getQuantity()));
                    }
                }
            }

            PaymentRepositoryPostgres.createForOrder(conn,orderId);
            events.publish(conn, OrderEvent.statusChanged(orderId, order.getStatus()));

            return com.example.smartfooddeliverysystem.model.order.OrderFactory.restore(orderId, order.getCustomerId(), order.getRestaurantId(),
                    order.getStatus(), order.getDeliveryAddress(), order.getDeliveryLatitude(),
                    order.getDeliveryLongitude(), order.getPricing(), createdAt, savedItems, order.getDriverId(),order.getType(),order.getScheduledFor(),order.getPreparationReleaseAt(),null,order.getConfirmationOpenAt());

        });
    }

    @Override
    public Optional<Order> findById(Long id) {
        String sql = "SELECT * FROM orders WHERE id = ?";
        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    List<OrderItem> items = findItemsByOrderId(id, conn);
                    return Optional.of(mapRow(rs, items));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find order by id", e);
        }
    }

    @Override
    public List<Order> findByCustomerId(Long customerId) {
        String sql = "SELECT * FROM orders WHERE customer_id = ? ORDER BY created_at DESC";
        List<Order> results = new ArrayList<>();

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Long orderId = rs.getLong("id");
                    List<OrderItem> items = findItemsByOrderId(orderId, conn);
                    results.add(mapRow(rs, items));
                }
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find orders by customer id", e);
        }
    }

    @Override
    public List<Order> findByRestaurantId(Long restaurantId) {
        String sql = "SELECT * FROM orders WHERE restaurant_id = ? ORDER BY created_at DESC";
        List<Order> results = new ArrayList<>();

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Long orderId = rs.getLong("id");
                    List<OrderItem> items = findItemsByOrderId(orderId, conn);
                    results.add(mapRow(rs, items));
                }
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find orders by restaurant id", e);
        }
    }

    private void requirePreparationOrCancellation(OrderStatus expected, OrderStatus next) {
        if (expected == null || !expected.canTransitionTo(next)) {
            throw new IllegalArgumentException("Invalid order status transition");
        }
        if (!expected.hasManagerAction()) {
            throw new IllegalArgumentException("Delivery transitions require the delivery workflow");
        }
    }

    private List<OrderItem> findItemsByOrderId(Long orderId, Connection conn) throws SQLException {
        String sql = "SELECT * FROM order_items WHERE order_id = ?";
        List<OrderItem> items = new ArrayList<>();

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    items.add(new OrderItem(
                            rs.getLong("id"),
                            rs.getLong("order_id"),
                            rs.getLong("menu_item_id"),
                            rs.getString("item_name"),
                            rs.getBigDecimal("unit_price"),
                            rs.getInt("quantity")
                    ));
                }
            }
        }
        return items;
    }

    private Order mapRow(ResultSet rs, List<OrderItem> items) throws SQLException {
        OrderPriceBreakdown pricing = new OrderPriceBreakdown(rs.getBigDecimal("food_subtotal"),
                rs.getBigDecimal("delivery_fee"), (Double) rs.getObject("delivery_distance_km"),
                rs.getBigDecimal("food_discount"),rs.getBigDecimal("free_delivery_saving"),
                rs.getBigDecimal("peak_surcharge"),rs.getBigDecimal("express_surcharge"),
                com.example.smartfooddeliverysystem.model.delivery.DeliveryType.valueOf(rs.getString("delivery_type")),
                rs.getString("promo_code"),true,null);
        if (pricing.totalAmount().compareTo(rs.getBigDecimal("total_amount")) != 0) {
            throw new SQLException("Stored order total does not match its price breakdown");
        }
        return com.example.smartfooddeliverysystem.model.order.OrderFactory.restore(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                rs.getLong("restaurant_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getString("delivery_address"),
                rs.getDouble("delivery_latitude"),
                rs.getDouble("delivery_longitude"),
                pricing,
                JdbcTimestamps.readInstant(rs, "created_at"),
                items,
                (Long) rs.getObject("driver_id"),
                com.example.smartfooddeliverysystem.model.order.OrderType.valueOf(rs.getString("order_type")),
                JdbcTimestamps.readInstant(rs,"scheduled_for"),JdbcTimestamps.readInstant(rs,"preparation_release_at"),
                (Double)rs.getObject("assigned_trip_distance_km"),JdbcTimestamps.readInstant(rs,"confirmation_open_at")
        );
    }
}
