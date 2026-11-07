package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import javax.sql.DataSource;
import java.sql.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeliveryRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-11-06T17:12:00+02:00");
    private DataSource source;
    private Connection connection;
    private PreparedStatement driverUpdate, orderUpdate, pickup;
    private ResultSet waiting, available;
    private OrderEventPublisher events;
    private DeliveryRepository repository;
    private MockedStatic<SettingsRepository> settings;
    private MockedStatic<DriverRepository> driverMapping;
    private Driver driver;

    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        events=mock(OrderEventPublisher.class);
        when(source.getConnection()).thenReturn(connection);
        repository=new DeliveryRepository(source,events,new ApplicationTime(Clock.fixed(NOW,ZoneOffset.UTC),ZoneOffset.UTC));
        settings=mockStatic(SettingsRepository.class);
        driverMapping=mockStatic(DriverRepository.class);
        driver=Driver.create(9L,"sami","1234567",0,0,40,Driver.VehicleType.CAR,Driver.DriverStatus.AVAILABLE,true,4,NOW,NOW);
        settings.when(()->SettingsRepository.readVehicleRules(connection)).thenReturn(Map.of(Driver.VehicleType.CAR,new DriverTypeRules(Driver.VehicleType.CAR,null,null,100,0)));
        ResultSet lock=mock(ResultSet.class);
        query("SELECT pg_advisory",lock);
        waiting=mock(ResultSet.class);
        when(waiting.next()).thenReturn(true,false);
        when(waiting.getLong("id")).thenReturn(100L);
        when(waiting.getLong("item_units")).thenReturn(2L);
        when(waiting.getString("order_type")).thenReturn("STANDARD");
        when(waiting.getTimestamp(eq("queue_time"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        query("SELECT o.id",waiting);
        available=mock(ResultSet.class);
        when(available.next()).thenReturn(true,false);
        query("SELECT * FROM drivers",available);
        driverMapping.when(()->DriverRepository.mapRow(available)).thenAnswer(call->driver);
        driverUpdate=update("UPDATE drivers",1);
        orderUpdate=update("UPDATE orders SET driver_id",1);
        pickup=update("UPDATE orders o SET",1);
    }

    @AfterEach
    void tearDown() { driverMapping.close(); settings.close(); }

    private void verifyNoAssignment() throws SQLException {
        verifyNoInteractions(events);
        verify(driverUpdate,never()).executeUpdate();
        verify(connection).commit();
    }

    @Test
    void testAssignNextReservesDriverAndPublishesBeforeCommit() throws SQLException {
        DeliveryTask result=repository.assignNext(new NearestDriverStrategy(),null).orElseThrow();
        assertEquals(100L,result.orderId());
        assertEquals(Driver.DriverStatus.BUSY,result.driver().getStatus());
        assertEquals(5,result.driver().getVersion());
        verify(driverUpdate).setNull(1,Types.DOUBLE);
        verify(driverUpdate).setLong(2,9L);
        verify(driverUpdate).setLong(3,4L);
        verify(orderUpdate).setLong(1,9L);
        verify(orderUpdate).setDouble(2,0);
        verify(orderUpdate).setLong(3,100L);
        var transaction=inOrder(connection,events);
        transaction.verify(connection).setAutoCommit(false);
        transaction.verify(events).publish(connection,OrderEvent.driverAssigned(100L));
        transaction.verify(connection).commit();
        transaction.verify(connection).close();
        verify(driverUpdate).close();
        verify(orderUpdate).close();
    }

    @Test
    void testTryAssignUsesRequestedDriverAndVersion() { assertTrue(repository.tryAssign(100L,9L,4)); }

    @Test
    void testRecordPickupBindsOwnershipAndPublishes() throws SQLException {
        assertTrue(repository.recordPickup(100L,7L));
        verify(pickup).setLong(1,100L);
        verify(pickup).setLong(2,7L);
        verify(events).publish(connection,OrderEvent.statusChanged(100L,OrderStatus.OUT_FOR_DELIVERY));
        verify(connection).commit();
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

    @Test
    void testAssignmentReturnsEmptyForEmptyQueue() throws SQLException {
        when(waiting.next()).thenReturn(false);
        assertTrue(repository.assignNext(new NearestDriverStrategy(),null).isEmpty());
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForNoAvailableDrivers() throws SQLException {
        when(available.next()).thenReturn(false);
        assertTrue(repository.assignNext(new NearestDriverStrategy(),null).isEmpty());
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForDifferentPriorityOrder() throws SQLException {
        
        assertTrue(repository.assignNext(new NearestDriverStrategy(),101L).isEmpty());
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForMissingRequestedDriver() throws SQLException {
        
        assertTrue(!repository.tryAssign(100L,8L,4));
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForStaleDriverVersion() throws SQLException {
        
        assertTrue(!repository.tryAssign(100L,9L,3));
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForNegativeItemCount() throws SQLException {
        when(waiting.getLong("item_units")).thenReturn(-1L);
        assertTrue(repository.assignNext(new NearestDriverStrategy(),null).isEmpty());
        verifyNoAssignment();
    }

    @Test
    void testAssignmentReturnsEmptyForOverflowItemCount() throws SQLException {
        when(waiting.getLong("item_units")).thenReturn(2147483648L);
        assertTrue(repository.assignNext(new NearestDriverStrategy(),null).isEmpty());
        verifyNoAssignment();
    }

    @Test
    void testAssignmentRollsBackDriverConflict() throws SQLException {
        when(driverUpdate.executeUpdate()).thenReturn(0);
        var error=assertThrows(RuntimeException.class,()->repository.tryAssign(100L,9L,4));
        assertEquals("Driver assignment failed",error.getMessage());
        verify(connection).rollback();
        verify(connection,never()).commit();
        verifyNoInteractions(events);
    }

    @Test
    void testAssignmentRollsBackOrderConflict() throws SQLException {
        when(orderUpdate.executeUpdate()).thenReturn(0);
        var error=assertThrows(RuntimeException.class,()->repository.tryAssign(100L,9L,4));
        assertEquals("Driver assignment failed",error.getMessage());
        verify(connection).rollback();
        verify(connection,never()).commit();
        verifyNoInteractions(events);
    }

    @Test
    void testTryAssignRejectsMissingOrder() throws SQLException {
        assertThrows(IllegalArgumentException.class,()->repository.tryAssign(null,9L,4));
        verify(source,never()).getConnection();
    }

    @Test
    void testTryAssignRejectsMissingDriver() throws SQLException {
        assertThrows(IllegalArgumentException.class,()->repository.tryAssign(100L,null,4));
        verify(source,never()).getConnection();
    }

    @Test
    void testTryAssignRejectsNegativeVersion() throws SQLException {
        assertThrows(IllegalArgumentException.class,()->repository.tryAssign(100L,9L,-1));
        verify(source,never()).getConnection();
    }

    @Test
    void testPickupReturnsFalseOnConflict() throws SQLException {
        when(pickup.executeUpdate()).thenReturn(0);
        assertFalse(repository.recordPickup(100L,7L));
        verifyNoInteractions(events);
        verify(connection).commit();
    }

    @Test
    void testAssignmentRollsBackEventFailure() throws SQLException {
        SQLException failure=new SQLException("Event failed");
        doThrow(failure).when(events).publish(eq(connection),any());
        var error=assertThrows(RuntimeException.class,()->repository.tryAssign(100L,9L,4));
        assertSame(failure,error.getCause());
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testPickupRollsBackEventFailure() throws SQLException {
        SQLException failure=new SQLException("Event failed");
        doThrow(failure).when(events).publish(eq(connection),any());
        var error=assertThrows(RuntimeException.class,()->repository.recordPickup(100L,7L));
        assertSame(failure,error.getCause());
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testPickupRollsBackSqlFailure() throws SQLException {
        SQLException failure=new SQLException("Update failed");
        when(pickup.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.recordPickup(100L,7L));
        assertSame(failure,error.getCause());
        verify(connection).rollback();
        verifyNoInteractions(events);
    }

    @Test
    void testAssignmentReservesElectricRange() throws SQLException {
        driver=Driver.create(9L,"sami","1234567",0,0,40,Driver.VehicleType.ELECTRIC_VEHICLE,Driver.DriverStatus.AVAILABLE,true,4,NOW,NOW,0,0,25.0);
        settings.when(()->SettingsRepository.readVehicleRules(connection)).thenReturn(Map.of(Driver.VehicleType.ELECTRIC_VEHICLE,new DriverTypeRules(Driver.VehicleType.ELECTRIC_VEHICLE,null,null,100,0)));
        assertTrue(repository.tryAssign(100L,9L,4));
        verify(driverUpdate).setDouble(1,25.0);
    }

    @Test
    void testRequestedDriverMustBeEligibleEvenWhenAnotherDriverQualifies() throws SQLException {
        Driver eligible=driver;
        Driver insufficient=mock(Driver.class);
        when(insufficient.getId()).thenReturn(8L);
        when(insufficient.getVersion()).thenReturn(4L);
        when(insufficient.getVehicleType()).thenReturn(Driver.VehicleType.CAR);
        when(available.next()).thenReturn(true,true,false);
        driverMapping.when(()->DriverRepository.mapRow(available)).thenReturn(eligible,insufficient);
        assertFalse(repository.tryAssign(100L,8L,4));
        verify(driverUpdate,never()).executeUpdate();
    }
}
