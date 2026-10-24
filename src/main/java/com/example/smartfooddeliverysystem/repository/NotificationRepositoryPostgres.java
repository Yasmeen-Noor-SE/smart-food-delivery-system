package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.notification.*;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.repository.connection.JdbcTimestamps;
import java.time.Instant;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public class NotificationRepositoryPostgres implements NotificationRepository {
    private final DataSource source;

    public NotificationRepositoryPostgres() { source = null; }
    public NotificationRepositoryPostgres(DataSource source) { this.source = Objects.requireNonNull(source); }
    private DataSource source() { return source == null ? DatabaseConnectionManager.getDataSource() : source; }

    @Override
    public void createForOrder(Connection transaction, OrderEvent event) throws SQLException {
        String sql = "INSERT INTO notifications (recipient_user_id,type,title,message,related_order_id,event_key) "
                + "SELECT customer_id,?,?,?,?,? FROM orders WHERE id=? "
                + "ON CONFLICT (recipient_user_id,event_key) DO NOTHING";
        try (PreparedStatement statement = transaction.prepareStatement(sql)) {
            statement.setString(1, event.type().name());
            statement.setString(2, event.type().getTitle());
            statement.setString(3, event.type().messageFor(event.orderId()));
            statement.setLong(4, event.orderId());
            statement.setString(5, event.eventKey());
            statement.setLong(6, event.orderId());
            statement.executeUpdate();
        }
    }

    @Override
    public List<Notification> findByRecipient(Long recipientUserId, int limit, int offset) {
        String sql = "SELECT * FROM notifications WHERE recipient_user_id=? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?";
        try (Connection connection = source().getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, recipientUserId);
            statement.setInt(2, limit);
            statement.setInt(3, offset);
            try (ResultSet rows = statement.executeQuery()) {
                List<Notification> result = new ArrayList<>();
                while (rows.next()) {
                    Instant readAt = JdbcTimestamps.readInstant(rows, "read_at");
                    result.add(new Notification(rows.getLong("id"), rows.getLong("recipient_user_id"),
                        NotificationType.valueOf(rows.getString("type")), rows.getString("title"), rows.getString("message"),
                        (Long) rows.getObject("related_order_id"), JdbcTimestamps.readInstant(rows, "created_at"), readAt));
                }
                return List.copyOf(result);
            }
        } catch (SQLException e) { throw new RuntimeException("Unable to load notifications", e); }
    }

    @Override
    public List<Notification> findBefore(Long recipientUserId, int limit, Instant createdAt, Long id) {
        String sql = "SELECT * FROM notifications WHERE recipient_user_id=?"
                + (createdAt == null ? "" : " AND (created_at,id) < (?,?)")
                + " ORDER BY created_at DESC,id DESC LIMIT ?";
        try (Connection connection = source().getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, recipientUserId);
            int index = 2;
            if (createdAt != null) {
                statement.setTimestamp(index++, Timestamp.from(createdAt), java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")));
                statement.setLong(index++, id);
            }
            statement.setInt(index, limit);
            try (ResultSet rows = statement.executeQuery()) {
                List<Notification> result = new ArrayList<>();
                while (rows.next()) result.add(new Notification(rows.getLong("id"), rows.getLong("recipient_user_id"),
                        NotificationType.valueOf(rows.getString("type")), rows.getString("title"), rows.getString("message"),
                        (Long) rows.getObject("related_order_id"), JdbcTimestamps.readInstant(rows, "created_at"), JdbcTimestamps.readInstant(rows, "read_at")));
                return List.copyOf(result);
            }
        } catch (SQLException e) { throw new RuntimeException("Unable to load notifications", e); }
    }

    @Override
    public long countUnread(Long recipientUserId) {
        try (Connection connection = source().getConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT count(*) FROM notifications WHERE recipient_user_id=? AND read_at IS NULL")) {
            statement.setLong(1, recipientUserId);
            try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getLong(1); }
        } catch (SQLException e) { throw new RuntimeException("Unable to count unread notifications", e); }
    }

    @Override
    public boolean markAsRead(Long notificationId, Long recipientUserId) {
        try (Connection connection = source().getConnection(); PreparedStatement statement = connection.prepareStatement(
                "UPDATE notifications SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP) WHERE id=? AND recipient_user_id=?")) {
            statement.setLong(1, notificationId);
            statement.setLong(2, recipientUserId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) { throw new RuntimeException("Unable to mark notification as read", e); }
    }

    @Override
    public int markAllAsRead(Long recipientUserId) {
        try (Connection connection = source().getConnection(); PreparedStatement statement = connection.prepareStatement(
                "UPDATE notifications SET read_at=CURRENT_TIMESTAMP WHERE recipient_user_id=? AND read_at IS NULL")) {
            statement.setLong(1, recipientUserId);
            return statement.executeUpdate();
        } catch (SQLException e) { throw new RuntimeException("Unable to mark notifications as read", e); }
    }
}
