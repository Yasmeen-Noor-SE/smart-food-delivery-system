package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Manager;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RestaurantRepositoryPostgres implements RestaurantRepository {

    @Override
    public Restaurant applyAsManager(Manager manager, Restaurant restaurant) {
        String insertUserSql = "INSERT INTO users (email, password_hash, full_name, phone_number, role, is_active) " +
                "VALUES (?, ?, ?, ?, 'MANAGER', true) RETURNING id, created_at";

        String insertRestaurantSql = "INSERT INTO restaurants " +
                "(manager_id, name, street, city, latitude, longitude, status, proof_url) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?) RETURNING id, created_at";

        Connection conn = null;
        try {
            conn = DatabaseConnectionManager.getDataSource().getConnection();
            conn.setAutoCommit(false); // start transaction

            Long managerId;
            try (PreparedStatement stmt = conn.prepareStatement(insertUserSql)) {
                stmt.setString(1, manager.getEmail());
                stmt.setString(2, manager.getPasswordHash());
                stmt.setString(3, manager.getFullName());
                stmt.setString(4, manager.getPhoneNumber());

                try (ResultSet rs = stmt.executeQuery()) {
                    rs.next();
                    managerId = rs.getLong("id");
                }
            }

            Long restaurantId;
            LocalDateTime restaurantCreatedAt;
            try (PreparedStatement stmt = conn.prepareStatement(insertRestaurantSql)) {
                stmt.setLong(1, managerId);
                stmt.setString(2, restaurant.getName());
                stmt.setString(3, restaurant.getStreet());
                stmt.setString(4, restaurant.getCity());
                stmt.setDouble(5, restaurant.getLatitude());
                stmt.setDouble(6, restaurant.getLongitude());
                stmt.setString(7, restaurant.getProofUrl());

                try (ResultSet rs = stmt.executeQuery()) {
                    rs.next();
                    restaurantId = rs.getLong("id");
                    restaurantCreatedAt = rs.getTimestamp("created_at").toLocalDateTime();
                }
            }

            conn.commit(); // both inserts succeeded — make it permanent

            return new Restaurant(restaurantId, managerId, restaurant.getName(),
                    restaurant.getStreet(), restaurant.getCity(),
                    restaurant.getLatitude(), restaurant.getLongitude(),
                    RestaurantStatus.PENDING, restaurant.getProofUrl(), null, false,
                    restaurant.getDeliveryZoneRadiusKm(), restaurant.getMinimumOrderValue(),
                    restaurantCreatedAt);

        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback(); // something failed — undo everything
                } catch (SQLException rollbackEx) {
                    throw new RuntimeException("Failed to roll back transaction", rollbackEx);
                }
            }
            throw new RuntimeException("Failed to submit restaurant application", e);

        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true); // restore default before returning to pool
                    conn.close();
                } catch (SQLException e) {
                    throw new RuntimeException("Failed to close connection", e);
                }
            }
        }
    }

    @Override
    public Optional<Restaurant> findById(Long id) {
        String sql = "SELECT * FROM restaurants WHERE id = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find restaurant by id", e);
        }
    }

    @Override
    public Optional<Restaurant> findByManagerId(Long managerId) {
        String sql = "SELECT * FROM restaurants WHERE manager_id = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, managerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find restaurant by manager id", e);
        }
    }

    @Override
    public List<Restaurant> findByStatus(RestaurantStatus status) {
        String sql = "SELECT * FROM restaurants WHERE status = ?";
        List<Restaurant> results = new ArrayList<>();

        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.name());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find restaurants by status", e);
        }
    }

    @Override
    public void updateStatus(Long restaurantId, RestaurantStatus newStatus) {
        String sql = "UPDATE restaurants SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, newStatus.name());
            stmt.setLong(2, restaurantId);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update restaurant status", e);
        }
    }

    // added to get the opened and the approved resturents
    @Override
    public List<Restaurant> findOpenRestaurants() {
        String sql = "SELECT * FROM restaurants WHERE status = 'APPROVED' AND is_open = true";
        List<Restaurant> results = new ArrayList<>();

        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                results.add(mapRow(rs));
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find open restaurants", e);
        }
    }

    private Restaurant mapRow(ResultSet rs) throws SQLException {
        return new Restaurant(
                rs.getLong("id"),
                rs.getLong("manager_id"),
                rs.getString("name"),
                rs.getString("street"),
                rs.getString("city"),
                rs.getDouble("latitude"),
                rs.getDouble("longitude"),
                RestaurantStatus.valueOf(rs.getString("status")),
                rs.getString("proof_url"),
                rs.getString("icon_url"),
                rs.getBoolean("is_open"),
                rs.getDouble("delivery_zone_radius_km"),
                rs.getBigDecimal("minimum_order_value"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    @Override
    public void setOpen(Long restaurantId, boolean open) {
        String sql = "UPDATE restaurants SET is_open = ? WHERE id = ?";

        try (Connection conn = DatabaseConnectionManager.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, open);
            stmt.setLong(2, restaurantId);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update restaurant open status", e);
        }
    }
}