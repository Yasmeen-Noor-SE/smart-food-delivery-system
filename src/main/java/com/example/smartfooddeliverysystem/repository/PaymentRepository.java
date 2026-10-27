package com.example.smartfooddeliverysystem.repository;
import java.util.ConcurrentModificationException;
import com.example.smartfooddeliverysystem.model.payment.Payment.PaymentMethod;
import com.example.smartfooddeliverysystem.model.payment.Payment.PaymentStatus;

import com.example.smartfooddeliverysystem.model.payment.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.repository.connection.*;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public final class PaymentRepository {
    private final DataSource source;
    private final OrderEventPublisher events;
    public PaymentRepository(OrderEventPublisher events){source=null;this.events=Objects.requireNonNull(events);}
    public PaymentRepository(DataSource source,OrderEventPublisher events){this.source=Objects.requireNonNull(source);this.events=Objects.requireNonNull(events);}
    private DataSource source(){return source==null?DatabaseConnectionManager.getInstance().getDataSource():source;}

    static void createForOrder(Connection connection,Long orderId)throws SQLException {
        String sql="INSERT INTO payments(order_id,method,status,amount_due) SELECT id,'CASH','UNPAID',total_amount FROM orders WHERE id=?";
        try(PreparedStatement statement=connection.prepareStatement(sql)){
            statement.setLong(1,orderId);
            if(statement.executeUpdate()!=1)throw new ConcurrentModificationException("Unable to create the order's cash payment");
        }
    }
    static void cancelForOrder(Connection connection,Long orderId)throws SQLException {
        try(PreparedStatement statement=connection.prepareStatement("UPDATE payments SET status='CANCELLED' WHERE order_id=? AND status='UNPAID'")){
            statement.setLong(1,orderId);
            if(statement.executeUpdate()!=1)throw new ConcurrentModificationException("Payment changed or is missing. Refresh the order before cancelling.");
        }
    }
    public Optional<Payment> findByOrderId(Long orderId){return query("SELECT p.* FROM payments p WHERE p.order_id=?",orderId).stream().findFirst();}
    public List<Payment> findByCustomerId(Long customerId){return query("SELECT p.* FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.customer_id=? ORDER BY p.id DESC",customerId);}
    public List<Payment> findByRestaurantId(Long restaurantId){return query("SELECT p.* FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.restaurant_id=? ORDER BY p.id DESC",restaurantId);}
    private List<Payment> query(String sql,Long id){
        try(Connection connection=source().getConnection();PreparedStatement statement=connection.prepareStatement(sql)){
            statement.setLong(1,id);
            try(ResultSet rows=statement.executeQuery()){
                List<Payment> values=new ArrayList<>();while(rows.next())values.add(map(rows));return List.copyOf(values);
            }
        }catch(SQLException e){throw new RuntimeException("Unable to load payments. Check migration 009.",e);}
    }
    public Payment collectCashAndCompleteDelivery(Long orderId,Long managerId,BigDecimal cashReceived){
        BigDecimal cash=Payment.money(cashReceived);
        if(orderId==null || orderId<=0 || managerId==null || managerId<=0)throw new IllegalArgumentException("Invalid order or manager ID");
        return JdbcSupport.execute(source(),"Unable to record cash collection and delivery",connection->{
            String lookup="SELECT p.*,o.total_amount AS order_total,o.driver_id,o.delivery_latitude,o.delivery_longitude FROM orders o JOIN payments p ON p.order_id=o.id JOIN restaurants r ON r.id=o.restaurant_id JOIN users u ON u.id=? "
                +"WHERE o.id=? AND o.status='OUT_FOR_DELIVERY' AND o.driver_id IS NOT NULL AND r.manager_id=u.id AND r.status='APPROVED' AND u.role='MANAGER' AND u.is_active FOR UPDATE OF o,p FOR SHARE OF r,u";
            Payment current;long driverId;double latitude,longitude;
            try(PreparedStatement statement=connection.prepareStatement(lookup)){
                statement.setLong(1,managerId);statement.setLong(2,orderId);
                try(ResultSet rows=statement.executeQuery()){
                    if(!rows.next())throw new ConcurrentModificationException("Order, payment, or restaurant ownership changed. Refresh and retry.");
                    current=map(rows);
                    if(current.amountDue().compareTo(rows.getBigDecimal("order_total"))!=0)throw new ConcurrentModificationException("Payment amount does not match the saved order total");
                    driverId=rows.getLong("driver_id");latitude=rows.getDouble("delivery_latitude");longitude=rows.getDouble("delivery_longitude");
                }
            }
            if(current.status()!=PaymentStatus.UNPAID)throw new ConcurrentModificationException("Cash has already been collected or the payment is cancelled");
            BigDecimal change=current.changeFor(cash);
            String update="UPDATE payments SET status='PAID',cash_received=?,change_given=?,collected_by_user_id=?,paid_at=CURRENT_TIMESTAMP WHERE id=? AND status='UNPAID' RETURNING *";
            Payment paid;
            try(PreparedStatement statement=connection.prepareStatement(update)){
                statement.setBigDecimal(1,cash);statement.setBigDecimal(2,change);statement.setLong(3,managerId);statement.setLong(4,current.id());
                try(ResultSet rows=statement.executeQuery()){
                    if(!rows.next())throw new ConcurrentModificationException("Payment changed. Refresh and retry.");paid=map(rows);
                }
            }
            String release="UPDATE drivers SET status=CASE WHEN vehicle_type='ELECTRIC_VEHICLE' AND (remaining_range_km IS NULL OR remaining_range_km<=0) THEN 'OFFLINE' ELSE 'AVAILABLE' END,latitude=?,longitude=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND status='BUSY' AND is_active";
            try(PreparedStatement statement=connection.prepareStatement(release)){
                statement.setDouble(1,latitude);statement.setDouble(2,longitude);statement.setLong(3,driverId);
                if(statement.executeUpdate()!=1)throw new ConcurrentModificationException("Assigned driver changed. Refresh and retry.");
            }
            try(PreparedStatement statement=connection.prepareStatement("UPDATE orders SET status='DELIVERED' WHERE id=? AND status='OUT_FOR_DELIVERY'")){
                statement.setLong(1,orderId);if(statement.executeUpdate()!=1)throw new ConcurrentModificationException("Order changed. Refresh and retry.");
            }
            events.publish(connection,OrderEvent.statusChanged(orderId,OrderStatus.DELIVERED));
            return paid;
        });
    }
    private static Payment map(ResultSet rows)throws SQLException {
        return new Payment(rows.getLong("id"),rows.getLong("order_id"),PaymentMethod.valueOf(rows.getString("method")),PaymentStatus.valueOf(rows.getString("status")),
            rows.getBigDecimal("amount_due"),rows.getBigDecimal("cash_received"),rows.getBigDecimal("change_given"),(Long)rows.getObject("collected_by_user_id"),
            JdbcSupport.readInstant(rows,"created_at"),JdbcSupport.readInstant(rows,"paid_at"));
    }
}
