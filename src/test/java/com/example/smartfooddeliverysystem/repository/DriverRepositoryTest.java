package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DriverRepositoryTest {
    private static final Instant NOW=Instant.parse("2026-11-05T16:24:00+02:00");
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private DriverRepository repository;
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
        repository=new DriverRepository(source);
    }
    private Driver driver(Double range) {
        return Driver.create(9L,"mohammed","1234567",31,35,40,range==null?VehicleType.CAR:VehicleType.ELECTRIC_VEHICLE,DriverStatus.OFFLINE,true,4,NOW,NOW,30,34,range);
    }
    private void arrangeRow() throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(9L);
        when(rows.getString("full_name")).thenReturn("mohammed");
        when(rows.getString("phone_number")).thenReturn("1234567");
        when(rows.getDouble("latitude")).thenReturn(31.0);
        when(rows.getDouble("longitude")).thenReturn(35.0);
        when(rows.getDouble("average_speed_kmh")).thenReturn(40.0);
        when(rows.getString("vehicle_type")).thenReturn("CAR");
        when(rows.getString("status")).thenReturn("OFFLINE");
        when(rows.getBoolean("is_active")).thenReturn(true);
        when(rows.getLong("version")).thenReturn(4L);
        when(rows.getDouble("base_latitude")).thenReturn(30.0);
        when(rows.getDouble("base_longitude")).thenReturn(34.0);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
        when(rows.getTimestamp(eq("updated_at"),any(Calendar.class))).thenReturn(Timestamp.from(NOW));
    }
    private void assertMapped(Driver result) {
        assertAll(
            ()->assertEquals(9L,result.getId()),
            ()->assertEquals("mohammed",result.getFullName()),
            ()->assertEquals("1234567",result.getPhoneNumber()),
            ()->assertEquals(31,result.getLatitude()),
            ()->assertEquals(35,result.getLongitude()),
            ()->assertEquals(40,result.getAverageSpeedKmh()),
            ()->assertEquals(VehicleType.CAR,result.getVehicleType()),
            ()->assertEquals(DriverStatus.OFFLINE,result.getStatus()),
            ()->assertTrue(result.isActive()),
            ()->assertEquals(4,result.getVersion()),
            ()->assertEquals(30,result.getBaseLatitude()),
            ()->assertEquals(34,result.getBaseLongitude()),
            ()->assertEquals(NOW,result.getCreatedAt()),
            ()->assertEquals(NOW,result.getUpdatedAt()),
            ()->assertNull(result.getRemainingRangeKm()));
    }
    private void verifyDetails() throws SQLException {
        verify(statement).setString(1,"mohammed");
        verify(statement).setString(2,"1234567");
        verify(statement).setDouble(3,31);
        verify(statement).setDouble(4,35);
        verify(statement).setDouble(5,40);
        verify(statement).setString(6,"CAR");
        verify(statement).setString(7,"OFFLINE");
        verify(statement).setDouble(8,30);
        verify(statement).setDouble(9,34);
        verify(statement).setNull(10,Types.DOUBLE);
    }

    @Test
    void testFindByIdReturnsMappedDriverAndBindsParameters() throws Exception {
        arrangeRow();
        
        Driver result=repository.findById(9L).orElseThrow();
        
        assertMapped(result);
        verify(statement).setLong(1,9L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByIdReturnsEmptyOnMissingRow() throws Exception {
        assertTrue(repository.findById(9L).isEmpty());
    }

    @Test
    void testUpdateReturnsMappedDriverAndBindsParameters() throws Exception {
        arrangeRow();
        
        Driver result=repository.update(driver(null),4).orElseThrow();
        
        assertMapped(result);
        verifyDetails();
        verify(statement).setLong(11,9L);
        verify(statement).setLong(12,4L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testUpdateReturnsEmptyOnMissingRow() throws Exception {
        assertTrue(repository.update(driver(null),4).isEmpty());
    }

    @Test
    void testChangeAvailabilityReturnsMappedDriverAndBindsParameters() throws Exception {
        arrangeRow();
        
        Driver result=repository.changeAvailability(9L,4,DriverStatus.AVAILABLE).orElseThrow();
        
        assertMapped(result);
        verify(statement).setString(1,"AVAILABLE");
        verify(statement).setString(2,"AVAILABLE");
        verify(statement).setString(3,"AVAILABLE");
        verify(statement).setLong(4,9L);
        verify(statement).setLong(5,4L);
        verify(statement).setString(6,"AVAILABLE");
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testChangeAvailabilityReturnsEmptyOnMissingRow() throws Exception {
        assertTrue(repository.changeAvailability(9L,4,DriverStatus.AVAILABLE).isEmpty());
    }

    @Test
    void testUpdateRemainingRangeReturnsMappedDriverAndBindsParameters() throws Exception {
        arrangeRow();
        
        Driver result=repository.updateRemainingRange(9L,4,25).orElseThrow();
        
        assertMapped(result);
        verify(statement).setDouble(1,25);
        verify(statement).setLong(2,9L);
        verify(statement).setLong(3,4L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testUpdateRemainingRangeReturnsEmptyOnMissingRow() throws Exception {
        assertTrue(repository.updateRemainingRange(9L,4,25).isEmpty());
    }

    @Test
    void testCreateWrapsSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.create(driver(null)));
        assertEquals("Driver database operation failed",error.getMessage());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindAvailableWrapsSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findAvailable());
        assertEquals("Driver database operation failed",error.getMessage());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testCreateBindsDetailsAndReturnsGeneratedDriver() throws Exception {
        arrangeRow();
        assertMapped(repository.create(driver(null)));
        verifyDetails();
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testCreateBindsElectricRange() throws Exception {
        arrangeRow();
        when(rows.getString("vehicle_type")).thenReturn("ELECTRIC_VEHICLE");
        when(rows.getObject("remaining_range_km")).thenReturn(25.0);
        var result=repository.create(driver(25.0));
        assertEquals(25.0,result.getRemainingRangeKm());
        verify(statement).setDouble(10,25);
    }

    @Test
    void testUpdateBindsElectricRange() throws Exception {
        arrangeRow();
        when(rows.getString("vehicle_type")).thenReturn("ELECTRIC_VEHICLE");
        when(rows.getObject("remaining_range_km")).thenReturn(25.0);
        var result=repository.update(driver(25.0),4).orElseThrow();
        assertEquals(25.0,result.getRemainingRangeKm());
        verify(statement).setDouble(10,25);
    }

    @Test
    void testSearchActiveReturnsMappedRows() throws Exception {
        arrangeRow();
        var result=repository.searchActive("mohammed");
        assertEquals(1,result.size());
        assertMapped(result.get(0));
        verify(statement).setString(1,"mohammed");
        verify(statement).setString(2,"mohammed");
    }

    @Test
    void testFindAvailableReturnsMappedRows() throws Exception {
        arrangeRow();
        var result=repository.findAvailable();
        assertEquals(1,result.size());
        assertMapped(result.get(0));
        verify(statement,never()).setString(anyInt(),anyString());
    }

    @Test
    void testFindAvailableReturnsEmptyList() throws Exception {
        assertTrue(repository.findAvailable().isEmpty());
    }

    @Test
    void testDeactivateReturnsSuccess() throws Exception {
        when(statement.executeUpdate()).thenReturn(1);
        assertEquals(true,repository.deactivate(9L,4));
        verify(statement).setLong(1,9L);
        verify(statement).setLong(2,4L);
        verify(connection).close();
    }

    @Test
    void testDeactivateReturnsConflict() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertEquals(false,repository.deactivate(9L,4));
        verify(statement).setLong(1,9L);
        verify(statement).setLong(2,4L);
        verify(connection).close();
    }

    @Test
    void testDeactivateWrapsSqlFailure() throws Exception {
        SQLException failure=new SQLException("Write failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.deactivate(9L,4));
        assertSame(failure,error.getCause());
    }

    @Test
    void testCreateTranslatesDuplicatePhoneSqlState() throws Exception {
        SQLException failure=new SQLException("Duplicate","23505");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(ConcurrentModificationException.class,()->repository.create(driver(null)));
        assertEquals("This phone number is already registered",error.getMessage());
        assertSame(failure,error.getCause());
    }

}
