package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import com.example.smartfooddeliverysystem.repository.connection.*;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;
public class DeliveryRepository {
    private final DataSource source;
    private final OrderEventPublisher events;
    private final ApplicationTime time;
    public DeliveryRepository(DataSource source,OrderEventPublisher events){this(source,events,ApplicationTime.system());}
    public DeliveryRepository(DataSource source,OrderEventPublisher events,ApplicationTime time){this.source=Objects.requireNonNull(source);this.events=Objects.requireNonNull(events);this.time=Objects.requireNonNull(time);}
    public Optional<DeliveryTask> assignNext(DriverSelectionStrategy strategy,Long requestedOrder){return reserve(strategy,requestedOrder,null,null);}
    public boolean tryAssign(Long orderId,Long driverId,long version){
        if(orderId==null || driverId==null || version<0)throw new IllegalArgumentException("Valid order, driver and version are required");
        return reserve(new NearestDriverStrategy(),orderId,driverId,version).isPresent();
    }
    private Optional<DeliveryTask> reserve(DriverSelectionStrategy strategy,Long requestedOrder,Long requestedDriver,Long expectedVersion){
        return JdbcSupport.execute(source,"Driver assignment failed",c->{
            try(PreparedStatement lock=c.prepareStatement("SELECT pg_advisory_xact_lock(73642101)")){lock.executeQuery().close();}
            var rules=SettingsRepository.readVehicleRules(c);
            List<DeliveryTask> waiting=waiting(c);
            List<Driver> drivers=available(c);
            Instant now=time.now();
            Optional<DeliveryTask> candidate=DeliveryTask.selectNext(waiting,drivers,rules,strategy,now);
            if(candidate.isEmpty())return Optional.empty();
            DeliveryTask plan=candidate.get();
            if(requestedOrder!=null && !requestedOrder.equals(plan.orderId()))return Optional.empty();
            if(requestedDriver!=null){
                Driver specified=drivers.stream().filter(d->requestedDriver.equals(d.getId()) && d.getVersion()==expectedVersion).findFirst().orElse(null);
                if(specified==null)return Optional.empty();
                Long selectedOrder=plan.orderId();
                DeliveryTask order=waiting.stream().filter(o->o.orderId().equals(selectedOrder)).findFirst().orElseThrow();
                DeliveryRequirements trip=order.requirementsFor(specified);
                if(!specified.canDeliver(trip,rules.get(specified.getVehicleType())))return Optional.empty();
                plan=order.withDriver(specified);
            }
            Driver driver=plan.driver().reserve(plan.requirements(),rules.get(plan.driver().getVehicleType()),now);
            try(PreparedStatement s=c.prepareStatement("UPDATE drivers SET status='BUSY',version=version+1,remaining_range_km=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND version=? AND status='AVAILABLE' AND is_active")){
                if(driver.getRemainingRangeKm()==null)s.setNull(1,Types.DOUBLE);else s.setDouble(1,driver.getRemainingRangeKm());
                s.setLong(2,driver.getId());s.setLong(3,plan.driver().getVersion());
                if(s.executeUpdate()!=1)throw new SQLException("Driver changed while reserving assignment");
            }
            try(PreparedStatement s=c.prepareStatement("UPDATE orders SET driver_id=?,assigned_trip_distance_km=? WHERE id=? AND status='READY' AND driver_id IS NULL")){
                s.setLong(1,driver.getId());s.setDouble(2,plan.requirements().totalKm());s.setLong(3,plan.orderId());
                if(s.executeUpdate()!=1)throw new SQLException("Order changed while reserving assignment");
            }
            events.publish(c,OrderEvent.driverAssigned(plan.orderId()));
            return Optional.of(plan.withDriver(driver));
        });
    }
    private List<DeliveryTask> waiting(Connection c)throws SQLException {
        String sql="SELECT o.id,r.latitude AS restaurant_latitude,r.longitude AS restaurant_longitude,o.delivery_latitude,o.delivery_longitude,o.order_type,COALESCE(o.ready_at,o.created_at) AS queue_time,o.preparation_release_at,(SELECT COALESCE(SUM(i.quantity),0) FROM order_items i WHERE i.order_id=o.id) AS item_units FROM orders o JOIN restaurants r ON r.id=o.restaurant_id WHERE o.status='READY' AND o.driver_id IS NULL ORDER BY CASE WHEN o.order_type='EXPRESS' THEN 0 ELSE 1 END,COALESCE(o.ready_at,o.created_at),o.id FOR UPDATE OF o";
        List<DeliveryTask> result=new ArrayList<>();
        try(PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){
            while(r.next()){
                long units=r.getLong("item_units");if(units<0 || units>Integer.MAX_VALUE)continue;
                result.add(new DeliveryTask(r.getLong("id"),r.getDouble("restaurant_latitude"),r.getDouble("restaurant_longitude"),
                    r.getDouble("delivery_latitude"),r.getDouble("delivery_longitude"),(int)units,OrderType.valueOf(r.getString("order_type")),JdbcSupport.readInstant(r,"queue_time"),JdbcSupport.readInstant(r,"preparation_release_at")));
            }
        }
        return result;
    }
    private List<Driver> available(Connection c)throws SQLException {
        List<Driver> result=new ArrayList<>();
        try(PreparedStatement s=c.prepareStatement("SELECT * FROM drivers WHERE is_active AND status='AVAILABLE' ORDER BY id FOR UPDATE");ResultSet r=s.executeQuery()){
            while(r.next())result.add(DriverRepository.mapRow(r));
        }
        return result;
    }
    public boolean recordPickup(Long orderId, Long managerId) {
        String sql="UPDATE orders o SET status='OUT_FOR_DELIVERY' WHERE o.id=? AND o.status='READY' AND o.driver_id IS NOT NULL AND (o.preparation_release_at IS NULL OR o.preparation_release_at<=CURRENT_TIMESTAMP) "
                + "AND EXISTS(SELECT 1 FROM restaurants r WHERE r.id=o.restaurant_id AND r.manager_id=?) "
                + "AND EXISTS(SELECT 1 FROM drivers d WHERE d.id=o.driver_id AND d.status='BUSY' AND d.is_active)";
        return JdbcSupport.execute(source,"Unable to record pickup", c -> {
            try(PreparedStatement s=c.prepareStatement(sql)) {
                s.setLong(1,orderId); s.setLong(2,managerId);
                if(s.executeUpdate()!=1) return false;
            }
            events.publish(c,OrderEvent.statusChanged(orderId,OrderStatus.OUT_FOR_DELIVERY));
            return true;
        });
    }
}
