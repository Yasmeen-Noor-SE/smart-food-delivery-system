package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.repository.connection.*;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.OrderType;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;
public final class DeliveryAssignmentRepositoryPostgres implements DeliveryAssignmentRepository {
    private final DataSource source;
    private final OrderEventPublisher events;
    private final ApplicationTime time;
    private final DispatchPlanner planner=new DispatchPlanner();
    public DeliveryAssignmentRepositoryPostgres(){this(DatabaseConnectionManager.getDataSource());}
    public DeliveryAssignmentRepositoryPostgres(DataSource source){this(source,OrderEventPublisher.customerNotifications());}
    public DeliveryAssignmentRepositoryPostgres(DataSource source,OrderEventPublisher events){this(source,events,ApplicationTime.system());}
    public DeliveryAssignmentRepositoryPostgres(DataSource source,OrderEventPublisher events,ApplicationTime time){this.source=Objects.requireNonNull(source);this.events=Objects.requireNonNull(events);this.time=Objects.requireNonNull(time);}
    @Override public Optional<DriverAssignment> assignNext(DriverSelectionStrategy strategy,Long requestedOrder){return reserve(strategy,requestedOrder,null,null);}
    @Override public boolean tryAssign(Long orderId,Long driverId,long version){
        if(orderId==null || driverId==null || version<0)throw new IllegalArgumentException("Valid order, driver and version are required");
        return reserve(new NearestDriverStrategy(),orderId,driverId,version).isPresent();
    }
    private Optional<DriverAssignment> reserve(DriverSelectionStrategy strategy,Long requestedOrder,Long requestedDriver,Long expectedVersion){
        return JdbcTransactions.execute(source,"Driver assignment failed",c->{
            try(PreparedStatement lock=c.prepareStatement("SELECT pg_advisory_xact_lock(73642101)")){lock.executeQuery().close();}
            var rules=DriverTypeRulesRepositoryPostgres.readAll(c);
            List<DispatchOrder> waiting=waiting(c);
            List<Driver> drivers=available(c);
            Instant now=time.now();
            Optional<DispatchPlan> candidate=planner.plan(waiting,drivers,rules,strategy,now);
            if(candidate.isEmpty())return Optional.empty();
            DispatchPlan plan=candidate.get();
            if(requestedOrder!=null && !requestedOrder.equals(plan.orderId()))return Optional.empty();
            if(requestedDriver!=null){
                Driver specified=drivers.stream().filter(d->requestedDriver.equals(d.getId()) && d.getVersion()==expectedVersion).findFirst().orElse(null);
                if(specified==null)return Optional.empty();
                Long selectedOrder=plan.orderId();
                DispatchOrder order=waiting.stream().filter(o->o.orderId().equals(selectedOrder)).findFirst().orElseThrow();
                DeliveryRequirements trip=order.requirementsFor(specified);
                if(!specified.assess(trip,rules.get(specified.getVehicleType())).eligible())return Optional.empty();
                plan=new DispatchPlan(order.orderId(),specified,trip);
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
            return Optional.of(new DriverAssignment(plan.orderId(),driver,plan.requirements().totalKm()));
        });
    }
    private List<DispatchOrder> waiting(Connection c)throws SQLException {
        String sql="SELECT o.id,r.latitude AS restaurant_latitude,r.longitude AS restaurant_longitude,o.delivery_latitude,o.delivery_longitude,o.order_type,COALESCE(o.ready_at,o.created_at) AS queue_time,o.preparation_release_at,(SELECT COALESCE(SUM(i.quantity),0) FROM order_items i WHERE i.order_id=o.id) AS item_units FROM orders o JOIN restaurants r ON r.id=o.restaurant_id WHERE o.status='READY' AND o.driver_id IS NULL ORDER BY CASE WHEN o.order_type='EXPRESS' THEN 0 ELSE 1 END,COALESCE(o.ready_at,o.created_at),o.id FOR UPDATE OF o";
        List<DispatchOrder> result=new ArrayList<>();
        try(PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){
            while(r.next()){
                long units=r.getLong("item_units");if(units<0 || units>Integer.MAX_VALUE)throw new SQLException("Invalid order size");
                result.add(new DispatchOrder(r.getLong("id"),r.getDouble("restaurant_latitude"),r.getDouble("restaurant_longitude"),
                    r.getDouble("delivery_latitude"),r.getDouble("delivery_longitude"),(int)units,OrderType.valueOf(r.getString("order_type")),JdbcTimestamps.readInstant(r,"queue_time"),JdbcTimestamps.readInstant(r,"preparation_release_at")));
            }
        }
        return result;
    }
    private List<Driver> available(Connection c)throws SQLException {
        List<Driver> result=new ArrayList<>();
        try(PreparedStatement s=c.prepareStatement("SELECT * FROM drivers WHERE is_active AND status='AVAILABLE' ORDER BY id FOR UPDATE");ResultSet r=s.executeQuery()){
            while(r.next())result.add(DriverRepositoryPostgres.mapRow(r));
        }
        return result;
    }
}
