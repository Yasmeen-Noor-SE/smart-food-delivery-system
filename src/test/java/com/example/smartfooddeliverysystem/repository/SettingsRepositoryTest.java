package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalTime;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SettingsRepositoryTest {
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private SettingsRepository repository;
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
        repository=new SettingsRepository(source);
    }
    private PricingSettings pricing() {
        return new PricingSettings(new BigDecimal("5"),new BigDecimal("2"),true,LocalTime.of(11,0),LocalTime.of(13,0),new BigDecimal("1.5"),true,new BigDecimal("3"),true,new BigDecimal("50"),4);
    }
    private void arrangePricing() throws SQLException {
        PricingSettings value=pricing();
        when(rows.next()).thenReturn(true);
        when(rows.getBigDecimal("base_fee")).thenReturn(value.baseFee());
        when(rows.getBigDecimal("rate_per_km")).thenReturn(value.ratePerKm());
        when(rows.getBoolean("peak_enabled")).thenReturn(true);
        when(rows.getObject("peak_start",LocalTime.class)).thenReturn(value.peakStart());
        when(rows.getObject("peak_end",LocalTime.class)).thenReturn(value.peakEnd());
        when(rows.getBigDecimal("peak_multiplier")).thenReturn(value.peakMultiplier());
        when(rows.getBoolean("express_enabled")).thenReturn(true);
        when(rows.getBigDecimal("express_surcharge")).thenReturn(value.expressSurcharge());
        when(rows.getBoolean("free_delivery_enabled")).thenReturn(true);
        when(rows.getBigDecimal("free_delivery_threshold")).thenReturn(value.freeDeliveryThreshold());
        when(rows.getLong("version")).thenReturn(4L);
    }
    private void arrangeFulfillment() throws SQLException {
        when(rows.next()).thenReturn(true);
        when(rows.getInt(1)).thenReturn(30);
        when(rows.getInt(2)).thenReturn(120);
        when(rows.getLong(3)).thenReturn(4L);
    }
    private Map<VehicleType,DriverTypeRules> rules() {
        Map<VehicleType,DriverTypeRules> values=new EnumMap<>(VehicleType.class);
        for(VehicleType type:VehicleType.values()) values.put(type,new DriverTypeRules(type,10.0,20.0,50,4));
        return values;
    }
    private void arrangeRuleRows() throws SQLException {
        when(rows.next()).thenReturn(true,true,true,true,false);
        when(rows.getString("vehicle_type")).thenReturn("BICYCLE","MOTORCYCLE","CAR","ELECTRIC_VEHICLE");
        when(rows.getObject("max_delivery_km")).thenReturn(10.0);
        when(rows.getObject("max_trip_km")).thenReturn(20.0);
        when(rows.getInt("max_item_units")).thenReturn(50);
        when(rows.getLong("version")).thenReturn(4L);
    }

    @Test
    void testGetPricingMapsAllFields() throws Exception {
        arrangePricing();
        assertEquals(pricing(),repository.getPricing());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSavePricingBindsValuesAndVersion() throws Exception {
        arrangePricing();
        assertEquals(pricing(),repository.savePricing(pricing()));
        PricingSettings v=pricing();
        verify(statement).setBigDecimal(1,v.baseFee());
        verify(statement).setBigDecimal(2,v.ratePerKm());
        verify(statement).setBoolean(3,true);
        verify(statement).setObject(4,v.peakStart());
        verify(statement).setObject(5,v.peakEnd());
        verify(statement).setBigDecimal(6,v.peakMultiplier());
        verify(statement).setBoolean(7,true);
        verify(statement).setBigDecimal(8,v.expressSurcharge());
        verify(statement).setBoolean(9,true);
        verify(statement).setBigDecimal(10,v.freeDeliveryThreshold());
        verify(statement).setLong(11,4L);
    }

    @Test
    void testGetFulfillmentMapsValues() throws Exception {
        arrangeFulfillment();
        assertEquals(new FulfillmentSettings(30,120,4),repository.getFulfillment());
    }

    @Test
    void testSaveFulfillmentMapsValues() throws Exception {
        arrangeFulfillment();
        assertEquals(new FulfillmentSettings(30,120,4),repository.saveFulfillment(new FulfillmentSettings(30,120,4)));
        verify(statement).setInt(1,30);
        verify(statement).setInt(2,120);
        verify(statement).setLong(3,4L);
    }

    @Test
    void testGetPricingRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.getPricing());
        verify(connection).close();
    }

    @Test
    void testSavePricingRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.savePricing(pricing()));
        verify(connection).close();
    }

    @Test
    void testGetFulfillmentRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.getFulfillment());
        verify(connection).close();
    }

    @Test
    void testSaveFulfillmentRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.saveFulfillment(new FulfillmentSettings(30,120,4)));
        verify(connection).close();
    }

    @Test
    void testGetStrategyRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.getStrategy());
        verify(connection).close();
    }

    @Test
    void testSaveVehicleRuleRejectsMissingOrChangedRow() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.saveVehicleRule(rules().get(VehicleType.CAR)));
        verify(connection).close();
    }

    @Test
    void testGetPricingPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.getPricing());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSavePricingPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.savePricing(pricing()));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testGetVehicleRulesPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.getVehicleRules());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testGetVehicleRulesMapsAllVehicleTypes() throws Exception {
        arrangeRuleRows();
        assertEquals(rules(),repository.getVehicleRules());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testGetVehicleRulesRejectsIncompleteRules() throws Exception {
        var error=assertThrows(RuntimeException.class,()->repository.getVehicleRules());
        assertEquals("Vehicle rules are missing. Apply migration 007.",error.getCause().getMessage());
    }

    @Test
    void testSaveVehicleRuleBindsLimitedDistances() throws Exception {
        when(rows.next()).thenReturn(true);
        when(rows.getString("vehicle_type")).thenReturn("CAR");
        when(rows.getInt("max_item_units")).thenReturn(50);
        when(rows.getLong("version")).thenReturn(5L);
        when(rows.getObject("max_delivery_km")).thenReturn(10.0);
        when(rows.getObject("max_trip_km")).thenReturn(20.0);
        DriverTypeRules value=new DriverTypeRules(VehicleType.CAR,10.0,20.0,50,4);
        DriverTypeRules saved=repository.saveVehicleRule(value);
        assertEquals(5,saved.version());
        verify(statement).setDouble(1,10);
        verify(statement).setDouble(2,20);
        verify(statement).setInt(3,50);
        verify(statement).setString(4,"CAR");
        verify(statement).setLong(5,4L);
    }

    @Test
    void testSaveVehicleRuleBindsUnlimitedDistances() throws Exception {
        when(rows.next()).thenReturn(true);
        when(rows.getString("vehicle_type")).thenReturn("CAR");
        when(rows.getInt("max_item_units")).thenReturn(50);
        when(rows.getLong("version")).thenReturn(5L);
        
        DriverTypeRules value=new DriverTypeRules(VehicleType.CAR,null,null,50,4);
        DriverTypeRules saved=repository.saveVehicleRule(value);
        assertEquals(5,saved.version());
        verify(statement).setNull(1,Types.DOUBLE);
        verify(statement).setNull(2,Types.DOUBLE);
        verify(statement).setInt(3,50);
        verify(statement).setString(4,"CAR");
        verify(statement).setLong(5,4L);
    }

    @Test
    void testSaveAllVehicleRulesCommitsCompleteResult() throws Exception {
        arrangeRuleRows();
        when(rows.next()).thenReturn(true);
        assertEquals(rules(),repository.saveVehicleRules(rules()));
        verify(connection).setAutoCommit(false);
        verify(connection).commit();
        verify(connection,never()).rollback();
        verify(statement,times(4)).executeQuery();
    }

    @Test
    void testSaveAllVehicleRulesRejectsIncompleteInput() throws Exception {
        assertThrows(IllegalArgumentException.class,()->repository.saveVehicleRules(Map.of()));
        verifyNoInteractions(connection);
    }

    @Test
    void testSaveAllVehicleRulesRollsBackConflict() throws Exception {
        assertThrows(IllegalStateException.class,()->repository.saveVehicleRules(rules()));
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testGetStrategyMapsFASTEST() throws Exception {
        when(rows.next()).thenReturn(true);
        when(rows.getString(1)).thenReturn("FASTEST");
        assertEquals(AssignmentStrategyType.FASTEST,repository.getStrategy());
    }

    @Test
    void testSetStrategyBindsSelection() throws Exception {
        repository.setStrategy(AssignmentStrategyType.FASTEST);
        verify(statement).setString(1,"FASTEST");
        verify(statement).executeUpdate();
    }

    @Test
    void testSetStrategyPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Write failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.setStrategy(AssignmentStrategyType.NEAREST));
        assertSame(failure,error.getCause());
    }

}
