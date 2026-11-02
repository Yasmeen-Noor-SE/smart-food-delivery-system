package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.user.User.Role;

import com.example.smartfooddeliverysystem.repository.connection.JdbcSupport;

import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

public class UserRepository {
    private final javax.sql.DataSource source;
    public UserRepository() { source = null; }
    public UserRepository(javax.sql.DataSource source) { this.source = java.util.Objects.requireNonNull(source); }
    private Connection connection() throws SQLException { return (source == null ? DatabaseConnectionManager.getInstance().getDataSource() : source).getConnection(); }


    public Optional<User> findByEmail(String email) {
        String sql = "SELECT * FROM users WHERE lower(btrim(email)) = lower(btrim(?)) ORDER BY (email = ?) DESC, id LIMIT 2";

        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email);
            stmt.setString(2, email);
            Optional<User> result;
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    User matched = mapRow(rs);
                    if (rs.next() && !matched.getEmail().equals(email))
                        throw new IllegalStateException("Multiple accounts match this email. Use its exact spelling or contact an administrator.");
                    result = Optional.of(matched);
                } else {
                    result = Optional.empty();
                }
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find user by email", e);
        }
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT * FROM users WHERE id = ?";

        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            Optional<User> result;
            try (ResultSet rs = stmt.executeQuery()) {
                result = rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find user by id", e);
        }
    }

    public User save(User user) {
        String sql = "INSERT INTO users (email, password_hash, full_name, phone_number, role, is_active) " +
                "VALUES (?, ?, ?, ?, ?, ?) RETURNING id, created_at";

        try (Connection conn = connection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, user.getEmail());
            stmt.setString(2, user.getPasswordHash());
            stmt.setString(3, user.getFullName());
            stmt.setString(4, user.getPhoneNumber());
            stmt.setString(5, user.getRole().name());
            stmt.setBoolean(6, user.isActive());

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Long generatedId = rs.getLong("id");
                    Instant createdAt = JdbcSupport.readInstant(rs, "created_at");
                    return rebuildWithGeneratedFields(user, generatedId, createdAt);
                }
                throw new RuntimeException("Insert failed, no ID returned");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to save user", e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        Long id = rs.getLong("id");
        String email = rs.getString("email");
        String passwordHash = rs.getString("password_hash");
        String fullName = rs.getString("full_name");
        String phoneNumber = rs.getString("phone_number");
        Role role = Role.valueOf(rs.getString("role"));
        boolean active = rs.getBoolean("is_active");
        Instant createdAt = JdbcSupport.readInstant(rs, "created_at");

        return switch (role) {
            case ADMIN -> new Admin(id, email, passwordHash, fullName, phoneNumber, active, createdAt);
            case CUSTOMER -> new Customer(id, email, passwordHash, fullName, phoneNumber, active, createdAt, null);
            case MANAGER -> new Manager(id, email, passwordHash, fullName, phoneNumber, active, createdAt, null);
        };
    }

    private User rebuildWithGeneratedFields(User user, Long id, Instant createdAt) {
        return switch (user.getRole()) {
            case ADMIN -> new Admin(id, user.getEmail(), user.getPasswordHash(), user.getFullName(),
                    user.getPhoneNumber(), user.isActive(), createdAt);
            case CUSTOMER -> new Customer(id, user.getEmail(), user.getPasswordHash(), user.getFullName(),
                    user.getPhoneNumber(), user.isActive(), createdAt,
                    ((Customer) user).getDefaultDeliveryAddress());
            case MANAGER -> new Manager(id, user.getEmail(), user.getPasswordHash(), user.getFullName(),
                    user.getPhoneNumber(), user.isActive(), createdAt,
                    ((Manager) user).getRestaurantId());
        };
    }
}
