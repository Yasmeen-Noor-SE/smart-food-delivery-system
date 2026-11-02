package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.JdbcSupport;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

public class MenuItemRepository {
    private final DataSource dataSource;

    public MenuItemRepository() { dataSource = null; }
    public MenuItemRepository(DataSource dataSource) { this.dataSource = java.util.Objects.requireNonNull(dataSource); }
    private DataSource source() { return dataSource == null ? DatabaseConnectionManager.getInstance().getDataSource() : dataSource; }

    public MenuItem save(MenuItem menuItem) {
        String sql = "INSERT INTO menu_items " +
                "(restaurant_id, name, description, price, image_url, is_available, is_active) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id, created_at";

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, menuItem.getRestaurantId());
            stmt.setString(2, menuItem.getName());
            stmt.setString(3, menuItem.getDescription());
            stmt.setBigDecimal(4, menuItem.getPrice());
            stmt.setString(5, menuItem.getImageUrl());
            stmt.setBoolean(6, menuItem.isAvailable());
            stmt.setBoolean(7, menuItem.isActive());

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Long generatedId = rs.getLong("id");
                    Instant createdAt = JdbcSupport.readInstant(rs, "created_at");
                    return new MenuItem(generatedId, menuItem.getRestaurantId(), menuItem.getName(),
                            menuItem.getDescription(), menuItem.getPrice(), menuItem.getImageUrl(),
                            menuItem.isAvailable(), menuItem.isActive(), createdAt);
                }
                throw new RuntimeException("Insert failed, no ID returned");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to save menu item", e);
        }
    }

    public boolean isImageInUse(String url) {
        try (Connection connection = source().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT EXISTS (SELECT 1 FROM menu_items WHERE image_url = ?)")) {
            statement.setString(1, url);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new SQLException("Photo reference check returned no result");
                return rows.getBoolean(1);
            }
        } catch (SQLException error) { throw new RuntimeException("Unable to check menu photo references", error); }
    }

    public Optional<MenuItem> findById(Long id) {
        String sql = "SELECT * FROM menu_items WHERE id = ?";

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            Optional<MenuItem> result;
            try (ResultSet rs = stmt.executeQuery()) {
                result = rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find menu item by id", e);
        }
    }

    public List<MenuItem> findByRestaurantId(Long restaurantId) {
        String sql = "SELECT * FROM menu_items WHERE restaurant_id = ? AND is_active = true ORDER BY created_at";
        List<MenuItem> results = new ArrayList<>();

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find menu items by restaurant", e);
        }
    }

    public void update(MenuItem menuItem) {
        String sql = "UPDATE menu_items SET name = ?, description = ?, price = ?, image_url = ?, is_available = ? WHERE id = ? AND is_active = true";

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, menuItem.getName());
            stmt.setString(2, menuItem.getDescription());
            stmt.setBigDecimal(3, menuItem.getPrice());
            stmt.setString(4, menuItem.getImageUrl());
            stmt.setBoolean(5, menuItem.isAvailable());
            stmt.setLong(6, menuItem.getId());
            if (stmt.executeUpdate() != 1) throw new IllegalArgumentException("Menu item is no longer active. Refresh the menu.");

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update menu item", e);
        }
    }

    public void setAvailable(Long id, boolean available) {
        String sql = "UPDATE menu_items SET is_available = ? WHERE id = ? AND is_active = true";

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, available);
            stmt.setLong(2, id);
            if (stmt.executeUpdate() != 1) throw new IllegalArgumentException("Menu item changed or was removed. Refresh the menu.");

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update menu item availability", e);
        }
    }

    public void softDelete(Long id) {
        String sql = "UPDATE menu_items SET is_active = false WHERE id = ? AND is_active = true";

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            if (stmt.executeUpdate() != 1) throw new IllegalArgumentException("Menu item changed or was removed. Refresh the menu.");

        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete menu item", e);
        }
    }

    private MenuItem mapRow(ResultSet rs) throws SQLException {
        return new MenuItem(
                rs.getLong("id"),
                rs.getLong("restaurant_id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("price"),
                rs.getString("image_url"),
                rs.getBoolean("is_available"),
                rs.getBoolean("is_active"),
                JdbcSupport.readInstant(rs, "created_at")
        );
    }


    public List<MenuItem> findAvailableByRestaurantId(Long restaurantId) {
        String sql = "SELECT * FROM menu_items WHERE restaurant_id = ? AND is_active = true AND is_available = true ORDER BY created_at";
        List<MenuItem> results = new ArrayList<>();

        try (Connection conn = source().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find available menu items by restaurant", e);
        }
    }
}
