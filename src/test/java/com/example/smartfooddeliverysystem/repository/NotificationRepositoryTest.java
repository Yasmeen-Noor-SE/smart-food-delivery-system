package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.notification.*;
import com.example.smartfooddeliverysystem.model.notification.Notification.NotificationType;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationRepositoryTest {
    private static final Instant NOW=Instant.parse("2026-11-07T14:52:00+02:00");
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private NotificationRepository repository;
    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        statement=mock(PreparedStatement.class);
        rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(statement.executeUpdate()).thenReturn(1);
        repository=new NotificationRepository(source);
    }
    private void arrangeRow() throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(1L);
        when(rows.getLong("recipient_user_id")).thenReturn(5L);
        when(rows.getString("type")).thenReturn("ORDER_READY");
        when(rows.getString("title")).thenReturn("Order ready");
        when(rows.getString("message")).thenReturn("Ready for pickup");
        when(rows.getObject("related_order_id")).thenReturn(100L);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
    }
    private void assertMapped(Notification value) {
        assertEquals(new Notification(1L,5L,NotificationType.ORDER_READY,"Order ready","Ready for pickup",100L,NOW,null),value);
    }

    @Test
    void testCreateForOrderUsesSuppliedTransactionAndBindsEvent() throws Exception {
        OrderEvent event=OrderEvent.driverAssigned(100L);
        repository.createForOrder(connection,event);
        verify(statement).setString(1,"DRIVER_ASSIGNED");
        verify(statement).setString(2,event.type().getTitle());
        verify(statement).setString(3,event.type().messageFor(100L));
        verify(statement).setLong(4,100L);
        verify(statement).setString(5,event.eventKey());
        verify(statement).setLong(6,100L);
        verify(statement).executeUpdate();
        verify(statement).close();
        verifyNoInteractions(source);
        verify(connection,never()).commit();
        verify(connection,never()).close();
    }

    @Test
    void testCreateForOrderAllowsDuplicateEventWithZeroInsertedRows() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertDoesNotThrow(()->repository.createForOrder(connection,OrderEvent.driverAssigned(100L)));
    }

    @Test
    void testCreateForOrderPropagatesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Insert failed");
        when(statement.executeUpdate()).thenThrow(failure);
        assertSame(failure,assertThrows(SQLException.class,()->repository.createForOrder(connection,OrderEvent.driverAssigned(100L))));
        verify(statement).close();
    }

    @Test
    void testFindByRecipientMapsNotificationsAndBindsPagination() throws Exception {
        arrangeRow();
        var result=repository.findByRecipient(5L,20,10);
        assertEquals(1,result.size());
        assertMapped(result.get(0));
        assertThrows(UnsupportedOperationException.class,()->result.clear());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
        verify(statement).setLong(1,5L);
        verify(statement).setInt(2,20);
        verify(statement).setInt(3,10);
    }

    @Test
    void testFindByRecipientReturnsEmptyList() throws Exception {
        assertTrue(repository.findByRecipient(5L,20,10).isEmpty());
    }

    @Test
    void testFindByRecipientMapsReadTimeAndNullableOrder() throws Exception {
        arrangeRow();
        when(rows.getObject("related_order_id")).thenReturn(null);
        when(rows.getTimestamp(eq("read_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        Notification result=repository.findByRecipient(5L,20,10).get(0);
        assertEquals(NOW,result.readAt());
        assertNull(result.relatedOrderId());
    }

    @Test
    void testFindBeforeMapsNotificationsAndBindsCursor() throws Exception {
        arrangeRow();
        var result=repository.findBefore(5L,20,NOW,9L);
        assertEquals(1,result.size());
        assertMapped(result.get(0));
        assertThrows(UnsupportedOperationException.class,()->result.clear());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
        verify(statement).setLong(1,5L);
        verify(statement).setTimestamp(eq(2),eq(Timestamp.from(NOW)),argThat(calendar->calendar.getTimeZone().getID().equals("UTC")));
        verify(statement).setLong(3,9L);
        verify(statement).setInt(4,20);
        verify(connection).prepareStatement(contains("AND (created_at,id) < (?,?)"));
    }

    @Test
    void testFindBeforeReturnsEmptyList() throws Exception {
        assertTrue(repository.findBefore(5L,20,NOW,9L).isEmpty());
    }

    @Test
    void testFindBeforeWithoutCursorBindsOnlyRecipientAndLimit() throws Exception {
        repository.findBefore(5L,20,null,null);
        verify(statement).setLong(1,5L);
        verify(statement).setInt(2,20);
        verify(statement,never()).setTimestamp(anyInt(),any(),any());
        verify(connection).prepareStatement("SELECT * FROM notifications WHERE recipient_user_id=? ORDER BY created_at DESC,id DESC LIMIT ?");
    }

    @Test
    void testCountUnreadReturnsDatabaseCount() throws Exception {
        when(rows.getLong(1)).thenReturn(12L);
        assertEquals(12,repository.countUnread(5L));
        verify(statement).setLong(1,5L);
    }

    @Test
    void testMarkAsReadHandlesChanged() throws Exception {
        when(statement.executeUpdate()).thenReturn(1);
        assertEquals(true,repository.markAsRead(1L,5L));
        verify(statement).setLong(1,1L);
        verify(statement).setLong(2,5L);
    }

    @Test
    void testMarkAsReadHandlesMissingOrNotOwned() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertEquals(false,repository.markAsRead(1L,5L));
        verify(statement).setLong(1,1L);
        verify(statement).setLong(2,5L);
    }

    @Test
    void testMarkAllAsReadReturnsAffectedCount() throws Exception {
        when(statement.executeUpdate()).thenReturn(7);
        assertEquals(7,repository.markAllAsRead(5L));
        verify(statement).setLong(1,5L);
    }

    @Test
    void testFindByRecipientPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findByRecipient(5L,20,0));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindBeforePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findBefore(5L,20,NOW,1L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testCountUnreadPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.countUnread(5L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testMarkAsReadPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.markAsRead(1L,5L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testMarkAllAsReadPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.markAllAsRead(5L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

}

