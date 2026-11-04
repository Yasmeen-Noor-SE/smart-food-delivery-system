package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.Manager;
import org.junit.jupiter.api.*;
import java.sql.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.*;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RestaurantRepositoryTest {
    private static final Instant CREATED=Instant.parse("2026-11-04T07:19:32Z");
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private RestaurantRepository repository;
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
        repository=new RestaurantRepository(source);
    }
    private void arrangeRow() throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(1L);
        when(rows.getLong("manager_id")).thenReturn(7L);
        when(rows.getString("name")).thenReturn("azka burger");
        when(rows.getString("street")).thenReturn("rafeedia");
        when(rows.getString("city")).thenReturn("nablus");
        when(rows.getString("status")).thenReturn("APPROVED");
        when(rows.getString("proof_url")).thenReturn("proof");
        when(rows.getString("icon_url")).thenReturn("icon");
        when(rows.getDouble("latitude")).thenReturn(31.0);
        when(rows.getDouble("longitude")).thenReturn(35.0);
        when(rows.getDouble("delivery_zone_radius_km")).thenReturn(5.0);
        when(rows.getBigDecimal("minimum_order_value")).thenReturn(BigDecimal.TEN);
        when(rows.getBoolean("is_open")).thenReturn(true);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(CREATED));
    }
    private Manager manager() { return new Manager(null,"rami@example.test","hash","rami rami","1234567",true,null,null); }
    private Restaurant application() { return new Restaurant(null,null,"azka burger","rafeedia","nablus",31,35,RestaurantStatus.PENDING,"proof",null,false,5,BigDecimal.TEN,null); }
    private void assertMapped(Restaurant result) {
        assertAll(
            ()->assertEquals(1L,result.getId()),
            ()->assertEquals(7L,result.getManagerId()),
            ()->assertEquals("azka burger",result.getName()),
            ()->assertEquals("rafeedia",result.getStreet()),
            ()->assertEquals("nablus",result.getCity()),
            ()->assertEquals(31,result.getLatitude()),
            ()->assertEquals(35,result.getLongitude()),
            ()->assertEquals(RestaurantStatus.APPROVED,result.getStatus()),
            ()->assertEquals("proof",result.getProofUrl()),
            ()->assertEquals("icon",result.getIconUrl()),
            ()->assertTrue(result.isOpen()),
            ()->assertEquals(5,result.getDeliveryZoneRadiusKm()),
            ()->assertEquals(BigDecimal.TEN,result.getMinimumOrderValue()),
            ()->assertEquals(CREATED,result.getCreatedAt()));
    }

    @Test
    void testFindByIdMapsFieldsAndClosesResources() throws Exception {
        arrangeRow();
        
        var result=repository.findById(1L);
        
        assertMapped(result.orElseThrow());
        verify(connection).prepareStatement("SELECT * FROM restaurants WHERE id = ?");
        verify(statement).setLong(1,1L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByIdReturnsEmpty() throws Exception {
        assertTrue(repository.findById(1L).isEmpty());
        verify(connection).close();
    }

    @Test
    void testFindByIdPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Read failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findById(1L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByManagerIdMapsFieldsAndClosesResources() throws Exception {
        arrangeRow();
        
        var result=repository.findByManagerId(7L);
        
        assertMapped(result.orElseThrow());
        verify(connection).prepareStatement("SELECT * FROM restaurants WHERE manager_id = ?");
        verify(statement).setLong(1,7L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByManagerIdReturnsEmpty() throws Exception {
        assertTrue(repository.findByManagerId(7L).isEmpty());
        verify(connection).close();
    }

    @Test
    void testFindByStatusMapsFieldsAndClosesResources() throws Exception {
        arrangeRow();
        
        var result=repository.findByStatus(RestaurantStatus.APPROVED);
        
        assertMapped(result.get(0));
        verify(connection).prepareStatement("SELECT * FROM restaurants WHERE status = ?");
        verify(statement).setString(1,"APPROVED");
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByStatusReturnsEmpty() throws Exception {
        assertTrue(repository.findByStatus(RestaurantStatus.APPROVED).isEmpty());
        verify(connection).close();
    }

    @Test
    void testFindOpenRestaurantsMapsFieldsAndClosesResources() throws Exception {
        arrangeRow();
        
        var result=repository.findOpenRestaurants();
        
        assertMapped(result.get(0));
        verify(connection).prepareStatement("SELECT * FROM restaurants WHERE status = 'APPROVED' AND is_open = true");
        
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindOpenRestaurantsReturnsEmpty() throws Exception {
        assertTrue(repository.findOpenRestaurants().isEmpty());
        verify(connection).close();
    }

    @Test
    void testFindOpenRestaurantsPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Read failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findOpenRestaurants());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testApprovePendingApplication() throws Exception {
        repository.updateStatus(1L,RestaurantStatus.APPROVED);
        verify(statement).setString(1,"APPROVED");
        verify(statement).setLong(2,1L);
        verify(statement).executeUpdate();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testRejectPendingApplication() throws Exception {
        repository.updateStatus(1L,RestaurantStatus.REJECTED);
        verify(statement).setString(1,"REJECTED");
        verify(statement).setLong(2,1L);
        verify(statement).executeUpdate();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testUpdateStatusRejectsNull() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.updateStatus(1L,null));
        verify(source,never()).getConnection();
    }

    @Test
    void testUpdateStatusRejectsPending() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.updateStatus(1L,RestaurantStatus.PENDING));
        verify(source,never()).getConnection();
    }

    @Test
    void testUpdateStatusRejectsConcurrentChange() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class,()->repository.updateStatus(1L,RestaurantStatus.APPROVED));
        verify(connection).close();
    }

    @Test
    void testUpdateStatusWrapsSqlFailure() throws Exception {
        SQLException failure=new SQLException("Update failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.updateStatus(1L,RestaurantStatus.APPROVED));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSetOpenRejectsConcurrentChange() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class,()->repository.setOpen(1L,true));
        verify(connection).close();
    }

    @Test
    void testSetOpenWrapsSqlFailure() throws Exception {
        SQLException failure=new SQLException("Update failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.setOpen(1L,true));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSetOpenBindsOpen() throws Exception {
        repository.setOpen(1L,true);
        verify(statement).setBoolean(1,true);
        verify(statement).setLong(2,1L);
        verify(statement).executeUpdate();
    }

    @Test
    void testApplyAsManagerBindsAccountAndRestaurantAndCommits() throws Exception {
        PreparedStatement account=mock(PreparedStatement.class);
        PreparedStatement restaurant=mock(PreparedStatement.class);
        ResultSet accountRows=mock(ResultSet.class);
        when(connection.prepareStatement(startsWith("INSERT INTO users"))).thenReturn(account);
        when(connection.prepareStatement(startsWith("INSERT INTO restaurants"))).thenReturn(restaurant);
        when(account.executeQuery()).thenReturn(accountRows);
        when(accountRows.next()).thenReturn(true);
        when(accountRows.getLong("id")).thenReturn(7L);
        when(restaurant.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getLong("id")).thenReturn(1L);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(CREATED));
        
        Restaurant result=repository.applyAsManager(manager(),application());
        
        assertEquals(1L,result.getId());
        assertEquals(7L,result.getManagerId());
        assertEquals(CREATED,result.getCreatedAt());
        assertEquals(RestaurantStatus.PENDING,result.getStatus());
        assertFalse(result.isOpen());
        assertEquals("azka burger",result.getName());
        assertEquals("proof",result.getProofUrl());
        verify(account).setString(1,"rami@example.test");
        verify(account).setString(2,"hash");
        verify(account).setString(3,"rami rami");
        verify(account).setString(4,"1234567");
        verify(restaurant).setLong(1,7L);
        verify(restaurant).setString(2,"azka burger");
        verify(restaurant).setString(3,"rafeedia");
        verify(restaurant).setString(4,"nablus");
        verify(restaurant).setDouble(5,31);
        verify(restaurant).setDouble(6,35);
        verify(restaurant).setString(7,"proof");
        verify(accountRows).close();
        verify(rows).close();
        verify(account).close();
        verify(restaurant).close();
        verify(connection).setAutoCommit(false);
        verify(connection).commit();
        verify(connection,never()).rollback();
        verify(connection).close();
    }

    @Test
    void testApplyRollsBackMissingManagerId() throws Exception {
        when(rows.next()).thenReturn(false);
        var error=assertThrows(RuntimeException.class,()->repository.applyAsManager(manager(),application()));
        assertEquals("Application insert returned no ID",error.getCause().getMessage());
        verify(connection).rollback();
        verify(connection,never()).commit();
        verify(connection).close();
    }

    @Test
    void testApplyRollsBackMissingRestaurantId() throws Exception {
        when(rows.next()).thenReturn(true,false);
        var error=assertThrows(RuntimeException.class,()->repository.applyAsManager(manager(),application()));
        assertEquals("Application insert returned no ID",error.getCause().getMessage());
        verify(connection).rollback();
        verify(connection,never()).commit();
        verify(connection).close();
    }

    @Test
    void testApplyRollsBackInsertFailure() throws Exception {
        SQLException failure=new SQLException("Insert failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.applyAsManager(manager(),application()));
        assertEquals("Failed to submit restaurant application",error.getMessage());
        assertSame(failure,error.getCause());
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

}
