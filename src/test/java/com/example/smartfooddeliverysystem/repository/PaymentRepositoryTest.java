package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentRepositoryTest {
    private static final Instant NOW=Instant.parse("2026-11-06T02:00:00Z");
    private DataSource source;
    private Connection connection;
    private OrderEventPublisher events;
    private PaymentRepository repository;
    private PreparedStatement lookup,collect,release,complete;
    private ResultSet current,paid;
    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        events=mock(OrderEventPublisher.class);
        when(source.getConnection()).thenReturn(connection);
        repository=new PaymentRepository(source,events);
        current=paymentRows(false);
        paid=paymentRows(true);
        lookup=query("SELECT p.*",current);
        collect=query("UPDATE payments SET status='PAID'",paid);
        release=update("UPDATE drivers",1);
        complete=update("UPDATE orders",1);
    }
    private PreparedStatement query(String prefix,ResultSet rows) throws SQLException {
        PreparedStatement statement=mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        return statement;
    }
    private PreparedStatement update(String prefix,int count) throws SQLException {
        PreparedStatement statement=mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(count);
        return statement;
    }
    private ResultSet paymentRows(boolean collected) throws SQLException {
        ResultSet rows=mock(ResultSet.class);
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(1L);
        when(rows.getLong("order_id")).thenReturn(100L);
        when(rows.getString("method")).thenReturn("CASH");
        when(rows.getString("status")).thenReturn(collected?"PAID":"UNPAID");
        when(rows.getBigDecimal("amount_due")).thenReturn(BigDecimal.TEN);
        when(rows.getBigDecimal("order_total")).thenReturn(BigDecimal.TEN);
        when(rows.getLong("driver_id")).thenReturn(9L);
        when(rows.getDouble("delivery_latitude")).thenReturn(31.0);
        when(rows.getDouble("delivery_longitude")).thenReturn(35.0);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        if(collected) {
            when(rows.getBigDecimal("cash_received")).thenReturn(new BigDecimal("15.00"));
            when(rows.getBigDecimal("change_given")).thenReturn(new BigDecimal("5.00"));
            when(rows.getObject("collected_by_user_id")).thenReturn(7L);
            when(rows.getTimestamp(eq("paid_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        }
        return rows;
    }
    private Payment collectCash() { return repository.collectCashAndCompleteDelivery(100L,7L,new BigDecimal("15.00")); }
    private void verifyRollback() throws SQLException {
        verify(connection).rollback();
        verify(connection,never()).commit();
        verify(connection).close();
        verifyNoInteractions(events);
    }

    private void assertUnpaidPayment(Payment payment) {
        assertEquals(new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,
                BigDecimal.TEN,null,null,null,NOW,null),payment);
    }

    @Test
    void testFindByOrderIdMapsPaymentAndBindsId() throws Exception {
        var result=repository.findByOrderId(100L);
        verify(connection).prepareStatement("SELECT p.* FROM payments p WHERE p.order_id=?");
        Payment payment=result.orElseThrow();
        assertUnpaidPayment(payment);
        verify(lookup).setLong(1,100L);
        verify(current).close();
        verify(lookup).close();
        verify(connection).close();
    }

    @Test
    void testFindByOrderIdReturnsEmpty() throws Exception {
        when(current.next()).thenReturn(false);
        assertTrue(repository.findByOrderId(100L).isEmpty());
    }

    @Test
    void testFindByOrderIdPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Query failed");
        when(lookup.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findByOrderId(100L));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testFindByCustomerIdMapsPaymentAndBindsId() throws Exception {
        var result=repository.findByCustomerId(5L);
        verify(connection).prepareStatement("SELECT p.* FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.customer_id=? ORDER BY p.id DESC");
        Payment payment=result.get(0);
        assertUnpaidPayment(payment);
        verify(lookup).setLong(1,5L);
        verify(current).close();
        verify(lookup).close();
        verify(connection).close();
    }

    @Test
    void testFindByRestaurantIdMapsPaymentAndBindsId() throws Exception {
        var result=repository.findByRestaurantId(2L);
        verify(connection).prepareStatement("SELECT p.* FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.restaurant_id=? ORDER BY p.id DESC");
        Payment payment=result.get(0);
        assertUnpaidPayment(payment);
        verify(lookup).setLong(1,2L);
        verify(current).close();
        verify(lookup).close();
        verify(connection).close();
    }

    @Test
    void testCollectCashMapsPaidPaymentAndBindsTransaction() throws Exception {
        Payment result=collectCash();
        assertEquals(Payment.PaymentStatus.PAID,result.status());
        assertEquals(new BigDecimal("15.00"),result.cashReceived());
        assertEquals(new BigDecimal("5.00"),result.changeGiven());
        assertEquals(7L,result.collectedByUserId());
        assertEquals(NOW,result.paidAt());
        verify(lookup).setLong(1,7L);
        verify(lookup).setLong(2,100L);
        verify(collect).setBigDecimal(1,new BigDecimal("15.00"));
        verify(collect).setBigDecimal(2,new BigDecimal("5.00"));
        verify(collect).setLong(3,7L);
        verify(collect).setLong(4,1L);
        verify(release).setDouble(1,31);
        verify(release).setDouble(2,35);
        verify(release).setLong(3,9L);
        verify(complete).setLong(1,100L);
        var transaction=inOrder(connection,events);
        transaction.verify(connection).setAutoCommit(false);
        transaction.verify(events).publish(connection,OrderEvent.statusChanged(100L,OrderStatus.DELIVERED));
        transaction.verify(connection).commit();
        transaction.verify(connection).close();
    }

    @Test
    void testCollectRollsBackMissingOrder() throws Exception {
        when(current.next()).thenReturn(false);
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRollsBackMismatchedTotal() throws Exception {
        when(current.getBigDecimal("order_total")).thenReturn(new BigDecimal("11"));
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRollsBackCancelledPayment() throws Exception {
        when(current.getString("status")).thenReturn("CANCELLED");
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRollsBackPaymentConflict() throws Exception {
        when(paid.next()).thenReturn(false);
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRollsBackDriverConflict() throws Exception {
        when(release.executeUpdate()).thenReturn(0);
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRollsBackOrderConflict() throws Exception {
        when(complete.executeUpdate()).thenReturn(0);
        assertThrows(ConcurrentModificationException.class,()->collectCash());
        verifyRollback();
    }

    @Test
    void testCollectRejectsInsufficientCash() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.collectCashAndCompleteDelivery(100L,7L,BigDecimal.ONE));
        verifyRollback();
        verify(collect,never()).executeQuery();
    }

    @Test
    void testCollectRejectsNullOrder() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.collectCashAndCompleteDelivery(null,7L,BigDecimal.TEN));
        verify(source,never()).getConnection();
    }

    @Test
    void testCollectRejectsNullManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.collectCashAndCompleteDelivery(100L,null,BigDecimal.TEN));
        verify(source,never()).getConnection();
    }

    @Test
    void testCollectRollsBackEventFailure() throws Exception {
        SQLException failure=new SQLException("Event failed");
        doThrow(failure).when(events).publish(eq(connection),any());
        var error=assertThrows(RuntimeException.class,()->collectCash());
        assertSame(failure,error.getCause());
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testCollectRollsBackSqlFailure() throws Exception {
        SQLException failure=new SQLException("Update failed");
        when(collect.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->collectCash());
        assertSame(failure,error.getCause());
        verifyRollback();
    }

    @Test
    void testCreateForOrderBindsIdAndClosesStatement() throws Exception {
        PreparedStatement statement=update("INSERT INTO payments",1);
        PaymentRepository.createForOrder(connection,100L);
        verify(statement).setLong(1,100L);
        verify(statement).close();
    }

    @Test
    void testCreateForOrderRejectsConflict() throws Exception {
        update("INSERT INTO payments",0);
        assertThrows(ConcurrentModificationException.class,()->PaymentRepository.createForOrder(connection,100L));
    }

    @Test
    void testCancelForOrderBindsIdAndClosesStatement() throws Exception {
        PreparedStatement statement=update("UPDATE payments SET status='CANCELLED'",1);
        PaymentRepository.cancelForOrder(connection,100L);
        verify(statement).setLong(1,100L);
        verify(statement).close();
    }

    @Test
    void testCancelForOrderRejectsConflict() throws Exception {
        update("UPDATE payments SET status='CANCELLED'",0);
        assertThrows(ConcurrentModificationException.class,()->PaymentRepository.cancelForOrder(connection,100L));
    }

}

