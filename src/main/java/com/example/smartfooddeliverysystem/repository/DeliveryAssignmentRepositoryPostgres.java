package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import javax.sql.DataSource;
import java.sql.*;
import java.util.Objects;

public class DeliveryAssignmentRepositoryPostgres implements DeliveryAssignmentRepository {
    private final DataSource dataSource;
    private final OrderEventPublisher events;
    public DeliveryAssignmentRepositoryPostgres() { this(DatabaseConnectionManager.getDataSource()); }
    public DeliveryAssignmentRepositoryPostgres(DataSource source) { this(source, OrderEventPublisher.customerNotifications()); }
    public DeliveryAssignmentRepositoryPostgres(DataSource source, OrderEventPublisher events) {
        dataSource = Objects.requireNonNull(source); this.events = Objects.requireNonNull(events);
    }
    @Override public boolean tryAssign(Long orderId, Long driverId, long version) {
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                // Serialize dispatch across app instances without a background queue server.
                try (PreparedStatement lock = c.prepareStatement("SELECT pg_advisory_xact_lock(73642101)")) {
                    lock.executeQuery().close();
                }
                // Always reserve the oldest waiting order, never bypass it.
                try (PreparedStatement s = c.prepareStatement("SELECT id FROM orders WHERE id=? AND driver_id IS NULL AND status='READY' AND id=(SELECT id FROM orders WHERE status='READY' AND driver_id IS NULL ORDER BY created_at,id LIMIT 1) FOR UPDATE")) {
                    s.setLong(1,orderId);
                    try (ResultSet rs = s.executeQuery()) { if (!rs.next()) { c.rollback(); return false; } }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE drivers SET status='BUSY',version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND version=? AND is_active AND status='AVAILABLE'")) {
                    s.setLong(1,driverId); s.setLong(2,version);
                    if (s.executeUpdate()!=1) { c.rollback(); return false; }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE orders SET driver_id=? WHERE id=?")) {
                    s.setLong(1,driverId); s.setLong(2,orderId); s.executeUpdate();
                }
                events.publish(c, OrderEvent.driverAssigned(orderId));
                c.commit(); return true;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch (SQLException e) { throw new RuntimeException("Driver assignment failed",e); }
    }
}
