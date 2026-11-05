package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.ConcurrentModificationException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-11-05T12:15:00Z");
    private DataSource source;
    private Connection connection;
    private OrderEventPublisher events;
    private OrderRepository repository;
    private OrderPlacementChecks checks;
    private OrderRowMapper mapper;
    private PreparedStatement itemInsert;
    private MockedConstruction<OrderPlacementChecks> checkConstruction;
    private MockedConstruction<OrderRowMapper> mapperConstruction;
    private MockedStatic<PaymentRepository> payments;

    @BeforeEach
    void setUp() throws SQLException {
        source = mock(DataSource.class);
        connection = mock(Connection.class);
        events = mock(OrderEventPublisher.class);
        when(source.getConnection()).thenReturn(connection);
        checkConstruction = mockConstruction(OrderPlacementChecks.class);
        mapperConstruction = mockConstruction(OrderRowMapper.class);
        payments = mockStatic(PaymentRepository.class);
        repository = new OrderRepository(source, events);
        checks = checkConstruction.constructed().get(0);
        mapper = mapperConstruction.constructed().get(0);
    }

    @AfterEach
    void tearDown() {
        payments.close();
        mapperConstruction.close();
        checkConstruction.close();
    }

    @Test
    void testSaveBindsOrderAndItemsAndReturnsGeneratedIdentity() throws SQLException {
        PreparedStatement insert = successfulSave();
        Order original = newOrder(OrderType.STANDARD);
        Order saved = repository.save(original);
        assertEquals(100L, saved.getId());
        assertEquals(NOW, saved.getCreatedAt());
        assertEquals(200L, saved.getItems().get(0).getId());
        assertEquals(100L, saved.getItems().get(0).getOrderId());
        assertNull(original.getId());
        verify(insert).setLong(1, 5L);
        verify(insert).setLong(2, 1L);
        verify(insert).setString(3, "PENDING");
        verify(insert).setString(4, "al-wad");
        verify(insert).setDouble(5, 31);
        verify(insert).setDouble(6, 35);
        verify(insert).setBigDecimal(7, new BigDecimal("25.00"));
        verify(insert).setBigDecimal(8, new BigDecimal("20.00"));
        verify(insert).setBigDecimal(9, new BigDecimal("5.00"));
        verify(insert).setNull(10, Types.DOUBLE);
        verify(insert).setString(15, "STANDARD");
        verify(insert).setString(16, null);
        verify(insert).setString(17, "STANDARD");
        for (int index = 18; index <= 20; index++)
            verify(insert).setNull(index, Types.TIMESTAMP_WITH_TIMEZONE);
        verify(checks).validate(connection, original);
        payments.verify(() -> PaymentRepository.createForOrder(connection, 100L));
        var transaction = inOrder(connection, events);
        transaction.verify(connection).setAutoCommit(false);
        transaction.verify(events).publish(connection, OrderEvent.statusChanged(100L, OrderStatus.PENDING));
        transaction.verify(connection).commit();
        transaction.verify(connection).close();
        verify(itemInsert).setLong(1, 100L);
        verify(itemInsert).setLong(2, 10L);
        verify(itemInsert).setString(3, "Mujadara");
        verify(itemInsert).setBigDecimal(4, BigDecimal.TEN);
        verify(itemInsert).setInt(5, 2);
    }

    @Test
    void testSaveBindsScheduledTimesAndDeliveryDistance() throws SQLException {
        PreparedStatement insert = successfulSave();
        Order original = newOrder(OrderType.SCHEDULED);
        repository.save(original);
        verify(insert).setDouble(10, 3.0);
        verify(insert).setObject(18, original.getScheduledFor().atOffset(ZoneOffset.UTC));
        verify(insert).setObject(19, original.getPreparationReleaseAt().atOffset(ZoneOffset.UTC));
        verify(insert).setObject(20, original.getConfirmationOpenAt().atOffset(ZoneOffset.UTC));
    }

    @Test
    void testSaveRejectsInvalidOrdersBeforeConnecting() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> repository.save(null));
        assertThrows(IllegalArgumentException.class, () -> repository.save(storedOrder(100L)));
        Order confirmed = Order.create(null, 5L, 1L, OrderStatus.CONFIRMED, "al-wad", 0, 0, BigDecimal.TEN, NOW, List.of());
        assertThrows(IllegalArgumentException.class, () -> repository.save(confirmed));
        Order empty = Order.create(null, 5L, 1L, OrderStatus.PENDING, "al-wad", 0, 0, BigDecimal.TEN, NOW, List.of());
        assertThrows(IllegalArgumentException.class, () -> repository.save(empty));
        verify(source, never()).getConnection();
    }

    @Test
    void testSaveRollsBackPlacementConflictBeforeInserting() throws SQLException {
        Order order = newOrder(OrderType.STANDARD);
        var failure = new ConcurrentModificationException("Catalog changed");
        doThrow(failure).when(checks).validate(connection, order);
        assertSame(failure, assertThrows(ConcurrentModificationException.class, () -> repository.save(order)));
        verify(connection, never()).prepareStatement(anyString());
        verifyRollback();
    }

    @Test
    void testSaveRollsBackPaymentFailure() throws SQLException {
        successfulSave();
        var failure = new ConcurrentModificationException("Payment changed");
        payments.when(() -> PaymentRepository.createForOrder(connection, 100L)).thenThrow(failure);
        assertSame(failure, assertThrows(ConcurrentModificationException.class, () -> repository.save(newOrder(OrderType.STANDARD))));
        verifyRollback();
    }

    @Test
    void testSaveRollsBackNotificationFailure() throws SQLException {
        successfulSave();
        SQLException failure = new SQLException("Notification failed");
        doThrow(failure).when(events).publish(eq(connection), any());
        assertSame(failure, assertThrows(RuntimeException.class, () -> repository.save(newOrder(OrderType.STANDARD))).getCause());
        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void testFindByIdLoadsItemsAndDelegatesMapping() throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(true);
        PreparedStatement lookup = query("SELECT * FROM orders WHERE id", rows);
        ResultSet itemRows = mock(ResultSet.class);
        when(itemRows.next()).thenReturn(true, false);
        query("SELECT * FROM order_items WHERE order_id =", itemRows);
        OrderItem item = new OrderItem(200L, 100L, 10L, "Mujadara", BigDecimal.TEN, 2);
        when(mapper.mapItem(itemRows)).thenReturn(item);
        Order expected = storedOrder(100L);
        when(mapper.mapOrder(rows, List.of(item))).thenReturn(expected);
        assertSame(expected, repository.findById(100L).orElseThrow());
        verify(lookup).setLong(1, 100L);
        verify(rows).close();
        verify(itemRows).close();
        verify(connection).close();
    }

    @Test
    void testFindByIdReturnsEmptyWithoutLoadingItems() throws SQLException {
        query("SELECT * FROM orders", mock(ResultSet.class));
        assertTrue(repository.findById(100L).isEmpty());
        verify(connection, never()).prepareStatement(startsWith("SELECT * FROM order_items"));
    }

    @Test
    void testFindByCustomerBatchesItemsAndPreservesOrderAssociation() throws SQLException {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(true, true, false);
        PreparedStatement lookup = query("SELECT * FROM orders WHERE customer_id", rows);
        when(mapper.mapOrder(eq(rows), anyList())).thenReturn(storedOrder(100L), storedOrder(101L));
        ResultSet details = mock(ResultSet.class);
        when(details.next()).thenReturn(true, false);
        PreparedStatement batch = query("SELECT * FROM order_items WHERE order_id IN (?,?)", details);
        when(mapper.mapItem(details)).thenReturn(new OrderItem(200L, 100L, 10L, "Mujadara", BigDecimal.TEN, 2));
        List<Order> found = repository.findByCustomerId(5L);
        assertEquals(List.of(100L, 101L), found.stream().map(Order::getId).toList());
        assertEquals(200L, found.get(0).getItems().get(0).getId());
        assertTrue(found.get(1).getItems().isEmpty());
        verify(lookup).setLong(1, 5L);
        verify(batch).setLong(1, 100L);
        verify(batch).setLong(2, 101L);
    }

    @Test
    void testFindByRestaurantReturnsEmptyWithoutItemQuery() throws SQLException {
        PreparedStatement lookup = query("SELECT * FROM orders WHERE restaurant_id", mock(ResultSet.class));
        assertTrue(repository.findByRestaurantId(1L).isEmpty());
        verify(lookup).setLong(1, 1L);
        verify(connection, never()).prepareStatement(startsWith("SELECT * FROM order_items"));
    }

    @Test
    void testFindOrdersWrapsSqlFailure() throws SQLException {
        SQLException failure = new SQLException("Query failed");
        when(connection.prepareStatement(anyString())).thenThrow(failure);
        var error = assertThrows(RuntimeException.class, () -> repository.findByCustomerId(5L));
        assertEquals("Failed to load orders", error.getMessage());
        assertSame(failure, error.getCause());
    }

    @Test
    void testStatusUpdateBindsExpectedStageAndPublishes() throws SQLException {
        PreparedStatement update = update("UPDATE orders SET", 1);
        assertTrue(repository.updateStatusIfCurrent(100L, OrderStatus.PREPARING, OrderStatus.READY));
        verify(update).setLong(3, 100L);
        verify(update).setString(4, "PREPARING");
        for (int index : new int[]{1, 2, 5, 6, 7, 8}) verify(update).setString(index, "READY");
        verify(events).publish(connection, OrderEvent.statusChanged(100L, OrderStatus.READY));
        verify(connection).commit();
    }

    @Test
    void testCancellationAlsoCancelsPayment() throws SQLException {
        update("UPDATE orders SET", 1);
        assertTrue(repository.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED));
        payments.verify(() -> PaymentRepository.cancelForOrder(connection, 100L));
    }

    @Test
    void testStatusConflictDoesNotPublishOrCancelPayment() throws SQLException {
        update("UPDATE orders SET", 0);
        assertFalse(repository.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CANCELLED));
        verifyNoInteractions(events);
        payments.verifyNoInteractions();
    }

    @Test
    void testManagerUpdateBindsOwnershipAndStage() throws SQLException {
        PreparedStatement update = update("UPDATE orders o SET", 1);
        assertTrue(repository.updateStatusForManager(100L, 7L, OrderStatus.PENDING, OrderStatus.CONFIRMED));
        verify(update).setLong(3, 100L);
        verify(update).setLong(5, 7L);
        verify(update).setString(4, "PENDING");
        for (int index : new int[]{1, 2, 6, 7, 8}) verify(update).setString(index, "CONFIRMED");
        verify(events).publish(connection, OrderEvent.statusChanged(100L, OrderStatus.CONFIRMED));
    }

    @Test
    void testInvalidTransitionsAreRejectedBeforeConnecting() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusIfCurrent(100L, null, OrderStatus.READY));
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.READY));
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusIfCurrent(100L, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY));
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusForManager(100L, 7L, null, OrderStatus.READY));
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusForManager(100L, 7L, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY));
        assertThrows(IllegalArgumentException.class, () -> repository.updateStatusForManager(100L, 7L, OrderStatus.PENDING, OrderStatus.READY));
        verify(source, never()).getConnection();
    }

    @Test
    void testStatusUpdateRollsBackSqlFailure() throws SQLException {
        PreparedStatement update = update("UPDATE orders SET", 1);
        SQLException failure = new SQLException("Update failed");
        when(update.executeUpdate()).thenThrow(failure);
        assertSame(failure, assertThrows(RuntimeException.class, () -> repository.updateStatusIfCurrent(100L, OrderStatus.PENDING, OrderStatus.CONFIRMED)).getCause());
        verifyRollback();
    }

    private PreparedStatement query(String prefix, ResultSet rows) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        return statement;
    }

    private PreparedStatement update(String prefix, int count) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(count);
        return statement;
    }

    private PreparedStatement successfulSave() throws SQLException {
        ResultSet generated = mock(ResultSet.class);
        when(generated.getLong("id")).thenReturn(100L);
        when(generated.getTimestamp(eq("created_at"), any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        PreparedStatement insert = query("INSERT INTO orders ", generated);
        ResultSet itemId = mock(ResultSet.class);
        when(itemId.getLong("id")).thenReturn(200L);
        itemInsert = query("INSERT INTO order_items ", itemId);
        return insert;
    }

    private Order newOrder(OrderType type) {
        boolean scheduled = type == OrderType.SCHEDULED;
        OrderPriceBreakdown pricing = new OrderPriceBreakdown(new BigDecimal("20"), new BigDecimal("5"), scheduled ? 3.0 : null);
        return Order.restore(null, 5L, 1L, OrderStatus.PENDING, "al-wad", 31, 35, pricing, null,
                List.of(new OrderItem(10L, "Mujadara", BigDecimal.TEN, 2)), null, type,
                scheduled ? NOW.plusSeconds(7200) : null, scheduled ? NOW.plusSeconds(5400) : null, null);
    }

    private Order storedOrder(Long id) {
        return Order.create(id, 5L, 1L, OrderStatus.PENDING, "al-wad", 31, 35, BigDecimal.TEN, NOW, List.of());
    }

    private void verifyRollback() throws SQLException {
        verify(connection).rollback();
        verify(connection, never()).commit();
        verifyNoInteractions(events);
        verify(connection).close();
    }
}
