package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderRepositoryPostgres implements OrderRepository {

    @Override
    public boolean updateStatusIfCurrent(Long orderId, OrderStatus expected, OrderStatus next) {
        String sql = "UPDATE orders SET status = ? WHERE id = ? AND status = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, next.name());
            stmt.setLong(2, orderId);
            stmt.setString(3, expected.name());
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to change order status", e);
        }
    }

    @Override
    public boolean updateStatusForManager(Long orderId, Long managerId, OrderStatus expected, OrderStatus next) {
        String sql = "UPDATE orders o SET status = ? WHERE o.id = ? AND o.status = ? "
                + "AND EXISTS (SELECT 1 FROM restaurants r WHERE r.id = o.restaurant_id AND r.manager_id = ?)";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, next.name());
            stmt.setLong(2, orderId);
            stmt.setString(3, expected.name());
            stmt.setLong(4, managerId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update restaurant order status", e);
        }
    }

    @Override
    public Order save(Order order) {
        String insertOrderSql = "INSERT INTO orders " +
                "(customer_id, restaurant_id, status, delivery_address, delivery_latitude, delivery_longitude, total_amount) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id, created_at";

        String insertItemSql = "INSERT INTO order_items " +
                "(order_id, menu_item_id, item_name, unit_price, quantity) " +
                "VALUES (?, ?, ?, ?, ?) RETURNING id";

        Connection conn = null;
        try {
            conn = DatabaseConnectionManager.getDataSource().getConnection();
            conn.setAutoCommit(false);

            Long orderId;
            LocalDateTime createdAt;

            try (PreparedStatement stmt = conn.prepareStatement(insertOrderSql)) {
                stmt.setLong(1, order.getCustomerId());
                stmt.setLong(2, order.getRestaurantId());
                stmt.setString(3, order.getStatus().name());
                stmt.setString(4, order.getDeliveryAddress());
                stmt.setDouble(5, order.getDeliveryLatitude());
                stmt.setDouble(6, order.getDeliveryLongitude());
                stmt.setBigDecimal(7, order.getTotalAmount());

                try (ResultSet rs = stmt.executeQuery()) {
                    rs.next();
                    orderId = rs.getLong("id");
                    createdAt = rs.getTimestamp("created_at").toLocalDateTime();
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

            conn.commit();

            return new Order(orderId, order.getCustomerId(), order.getRestaurantId(),
                    order.getStatus(), order.getDeliveryAddress(), order.getDeliveryLatitude(),
                    order.getDeliveryLongitude(), order.getTotalAmount(), createdAt, savedItems);

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    throw new RuntimeException("Failed to roll back transaction", rollbackEx);
                }
            }
            throw new RuntimeException("Failed to save order", e);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    throw new RuntimeException("Failed to close connection", e);
                }
            }
        }
    }

    @Override
    public Optional<Order> findById(Long id) {
        String sql = "SELECT * FROM orders WHERE id = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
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

        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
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

        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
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

    @Override
    public void updateStatus(Long orderId, OrderStatus status) {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.name());
            stmt.setLong(2, orderId);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update order status", e);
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
        return new Order(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                rs.getLong("restaurant_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getString("delivery_address"),
                rs.getDouble("delivery_latitude"),
                rs.getDouble("delivery_longitude"),
                rs.getBigDecimal("total_amount"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                items,
                (Long) rs.getObject("driver_id")
        );
    }
}
