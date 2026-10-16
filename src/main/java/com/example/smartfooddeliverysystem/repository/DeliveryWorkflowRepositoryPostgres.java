package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.model.delivery.WaitingDelivery;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import com.example.smartfooddeliverysystem.repository.connection.JdbcTransactions;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public class DeliveryWorkflowRepositoryPostgres implements DeliveryWorkflowRepository {
    private final DataSource source;
    private final OrderEventPublisher events;
    public DeliveryWorkflowRepositoryPostgres() { this(DatabaseConnectionManager.getDataSource()); }
    public DeliveryWorkflowRepositoryPostgres(DataSource source) { this(source, OrderEventPublisher.customerNotifications()); }
    public DeliveryWorkflowRepositoryPostgres(DataSource source, OrderEventPublisher events) {
        this.source=Objects.requireNonNull(source); this.events=Objects.requireNonNull(events);
    }
    public List<WaitingDelivery> findWaitingOrders() {
        String sql="SELECT o.id,r.latitude,r.longitude FROM orders o JOIN restaurants r ON r.id=o.restaurant_id WHERE o.status='READY' AND o.driver_id IS NULL AND (o.preparation_release_at IS NULL OR o.preparation_release_at<=CURRENT_TIMESTAMP) ORDER BY CASE WHEN o.order_type='EXPRESS' THEN 0 ELSE 1 END,COALESCE(o.ready_at,o.created_at),o.id";
        try (Connection c=source.getConnection(); PreparedStatement s=c.prepareStatement(sql); ResultSet rs=s.executeQuery()) {
            List<WaitingDelivery> result=new ArrayList<>();
            while(rs.next()) result.add(new WaitingDelivery(rs.getLong(1),rs.getDouble(2),rs.getDouble(3)));
            return result;
        } catch(SQLException e) { throw new RuntimeException("Unable to load waiting orders",e); }
    }
    public boolean recordPickup(Long orderId, Long managerId) {
        String sql="UPDATE orders o SET status='OUT_FOR_DELIVERY' WHERE o.id=? AND o.status='READY' AND o.driver_id IS NOT NULL AND (o.preparation_release_at IS NULL OR o.preparation_release_at<=CURRENT_TIMESTAMP) "
                + "AND EXISTS(SELECT 1 FROM restaurants r WHERE r.id=o.restaurant_id AND r.manager_id=?) "
                + "AND EXISTS(SELECT 1 FROM drivers d WHERE d.id=o.driver_id AND d.status='BUSY' AND d.is_active)";
        return JdbcTransactions.execute(source,"Unable to record pickup", c -> {
            try(PreparedStatement s=c.prepareStatement(sql)) {
                s.setLong(1,orderId); s.setLong(2,managerId);
                if(s.executeUpdate()!=1) return false;
            }
            events.publish(c,OrderEvent.statusChanged(orderId,OrderStatus.OUT_FOR_DELIVERY));
            return true;
        });
    }
    public boolean completeDelivery(Long orderId, Long managerId) {
        try(Connection c=source.getConnection()) {
            c.setAutoCommit(false);
            try {
                long driverId; double latitude,longitude;
                String lookup="SELECT o.driver_id,o.delivery_latitude,o.delivery_longitude FROM orders o JOIN restaurants r ON r.id=o.restaurant_id WHERE o.id=? AND o.status='OUT_FOR_DELIVERY' AND o.driver_id IS NOT NULL AND r.manager_id=? FOR UPDATE OF o";
                try(PreparedStatement s=c.prepareStatement(lookup)) {
                    s.setLong(1,orderId); s.setLong(2,managerId);
                    try(ResultSet rs=s.executeQuery()) {
                        if(!rs.next()) { c.rollback(); return false; }
                        driverId=rs.getLong(1); latitude=rs.getDouble(2); longitude=rs.getDouble(3);
                    }
                }
                try(PreparedStatement s=c.prepareStatement("UPDATE drivers SET status=CASE WHEN vehicle_type='ELECTRIC_VEHICLE' AND (remaining_range_km IS NULL OR remaining_range_km<=0) THEN 'OFFLINE' ELSE 'AVAILABLE' END,latitude=?,longitude=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND status='BUSY' AND is_active")) {
                    s.setDouble(1,latitude); s.setDouble(2,longitude); s.setLong(3,driverId);
                    if(s.executeUpdate()!=1) { c.rollback(); return false; }
                }
                try(PreparedStatement s=c.prepareStatement("UPDATE orders SET status='DELIVERED' WHERE id=?")) {
                    s.setLong(1,orderId); s.executeUpdate();
                }
                events.publish(c,OrderEvent.statusChanged(orderId,OrderStatus.DELIVERED));
                c.commit(); return true;
            } catch(SQLException | RuntimeException e) {
                try { c.rollback(); } catch(SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch(SQLException e) { throw new RuntimeException("Unable to complete delivery",e); }
    }
}
