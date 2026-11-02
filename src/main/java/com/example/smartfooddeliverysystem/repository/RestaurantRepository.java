package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.JdbcSupport;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Manager;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RestaurantRepository {
    private final javax.sql.DataSource source;

    public RestaurantRepository() { source = null; }
    public RestaurantRepository(javax.sql.DataSource source) { this.source = java.util.Objects.requireNonNull(source); }
    private javax.sql.DataSource source() {
        return source == null ? DatabaseConnectionManager.getInstance().getDataSource() : source;
    }
    private Connection connection() throws SQLException { return source().getConnection(); }

    public Restaurant applyAsManager(Manager manager, Restaurant restaurant) {
        String insertUserSql = "INSERT INTO users (email, password_hash, full_name, phone_number, role, is_active) " +
                "VALUES (?, ?, ?, ?, 'MANAGER', true) RETURNING id, created_at";

        String insertRestaurantSql = "INSERT INTO restaurants " +
                "(manager_id, name, street, city, latitude, longitude, status, proof_url) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?) RETURNING id, created_at";

        return JdbcSupport.execute(source(), "Failed to submit restaurant application", conn -> {
            Long managerId;
            try (PreparedStatement stmt = conn.prepareStatement(insertUserSql)) {
                stmt.setString(1, manager.getEmail());
                stmt.setString(2, manager.getPasswordHash());
                stmt.setString(3, manager.getFullName());
                stmt.setString(4, manager.getPhoneNumber());

                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Application insert returned no ID");
                    managerId = rs.getLong("id");
                }
            }

            Long restaurantId;
            Instant restaurantCreatedAt;
            try (PreparedStatement stmt = conn.prepareStatement(insertRestaurantSql)) {
                stmt.setLong(1, managerId);
                stmt.setString(2, restaurant.getName());
                stmt.setString(3, restaurant.getStreet());
                stmt.setString(4, restaurant.getCity());
                stmt.setDouble(5, restaurant.getLatitude());
                stmt.setDouble(6, restaurant.getLongitude());
                stmt.setString(7, restaurant.getProofUrl());

                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Application insert returned no ID");
                    restaurantId = rs.getLong("id");
                    restaurantCreatedAt = JdbcSupport.readInstant(rs, "created_at");
                }
            }

            return new Restaurant(restaurantId, managerId, restaurant.getName(),
                    restaurant.getStreet(), restaurant.getCity(),
                    restaurant.getLatitude(), restaurant.getLongitude(),
                    RestaurantStatus.PENDING, restaurant.getProofUrl(), null, false,
                    restaurant.getDeliveryZoneRadiusKm(), restaurant.getMinimumOrderValue(),
                    restaurantCreatedAt);

        });
    }

    public Optional<Restaurant> findById(Long id) {
        String sql = "SELECT * FROM restaurants WHERE id = ?";
        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            Optional<Restaurant> result;
            try (ResultSet rs = stmt.executeQuery()) {
                result = rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find restaurant by id", e);
        }
    }

    public Optional<Restaurant> findByManagerId(Long managerId) {
        String sql = "SELECT * FROM restaurants WHERE manager_id = ?";
        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, managerId);
            Optional<Restaurant> result;
            try (ResultSet rs = stmt.executeQuery()) {
                result = rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find restaurant by manager id", e);
        }
    }

    public List<Restaurant> findByStatus(RestaurantStatus status) {
        String sql = "SELECT * FROM restaurants WHERE status = ?";
        List<Restaurant> results = new ArrayList<>();

        try (Connection conn = connection();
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

    public void updateStatus(Long restaurantId, RestaurantStatus newStatus) {
        if (newStatus != RestaurantStatus.APPROVED && newStatus != RestaurantStatus.REJECTED)
            throw new IllegalArgumentException("Choose Approved or Rejected");
        String sql = "UPDATE restaurants SET status = ? WHERE id = ? AND status = 'PENDING'";
        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, newStatus.name());
            stmt.setLong(2, restaurantId);
            if (stmt.executeUpdate() != 1)
                throw new IllegalArgumentException("Application changed or is no longer pending. Refresh the queue.");

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update restaurant status", e);
        }
    }

    public List<Restaurant> findOpenRestaurants() {
        String sql = "SELECT * FROM restaurants WHERE status = 'APPROVED' AND is_open = true";
        List<Restaurant> results = new ArrayList<>();

        try (Connection conn = connection();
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
                JdbcSupport.readInstant(rs, "created_at")
        );
    }

    public void setOpen(Long restaurantId, boolean open) {
        String sql = "UPDATE restaurants SET is_open = ? WHERE id = ? AND status = 'APPROVED'";

        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, open);
            stmt.setLong(2, restaurantId);
            if (stmt.executeUpdate() != 1)
                throw new IllegalArgumentException("Restaurant changed. Refresh before changing its open status.");

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update restaurant open status", e);
        }
    }
}
