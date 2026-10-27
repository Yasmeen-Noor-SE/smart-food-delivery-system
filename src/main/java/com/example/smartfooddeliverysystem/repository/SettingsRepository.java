package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;

import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalTime;
import java.util.*;

public class SettingsRepository {
    private final DataSource source;
    public SettingsRepository() { source=null; }
    public SettingsRepository(DataSource source) { this.source=Objects.requireNonNull(source); }
    private DataSource source() { return source==null?DatabaseConnectionManager.getInstance().getDataSource():source; }
    public PricingSettings getPricing() {
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT * FROM pricing_settings WHERE id=1");ResultSet r=s.executeQuery()) {
            if(!r.next()) throw new IllegalStateException("Pricing settings are missing. Apply migration 006.");
            return mapPricing(r);
        }catch(SQLException e){throw new RuntimeException("Unable to load pricing settings. Check migration 006.",e);}
    }
    public PricingSettings savePricing(PricingSettings v) {
        String sql="UPDATE pricing_settings SET base_fee=?,rate_per_km=?,peak_enabled=?,peak_start=?,peak_end=?,peak_multiplier=?,express_enabled=?,express_surcharge=?,free_delivery_enabled=?,free_delivery_threshold=?,version=version+1 WHERE id=1 AND version=? RETURNING *";
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement(sql)) {
            s.setBigDecimal(1,v.baseFee());s.setBigDecimal(2,v.ratePerKm());s.setBoolean(3,v.peakEnabled());
            s.setObject(4,v.peakStart());s.setObject(5,v.peakEnd());s.setBigDecimal(6,v.peakMultiplier());
            s.setBoolean(7,v.expressEnabled());s.setBigDecimal(8,v.expressSurcharge());
            s.setBoolean(9,v.freeDeliveryEnabled());s.setBigDecimal(10,v.freeDeliveryThreshold());s.setLong(11,v.version());
            try(ResultSet r=s.executeQuery()) {
                if(!r.next()) throw new IllegalStateException("Settings changed elsewhere. Reload before saving.");
                return mapPricing(r);
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save pricing settings",e);}
    }
    private PricingSettings mapPricing(ResultSet r)throws SQLException {
        return new PricingSettings(r.getBigDecimal("base_fee"),r.getBigDecimal("rate_per_km"),r.getBoolean("peak_enabled"),
                r.getObject("peak_start",LocalTime.class),r.getObject("peak_end",LocalTime.class),r.getBigDecimal("peak_multiplier"),
                r.getBoolean("express_enabled"),r.getBigDecimal("express_surcharge"),r.getBoolean("free_delivery_enabled"),
                r.getBigDecimal("free_delivery_threshold"),r.getLong("version"));
    }
    public FulfillmentSettings getFulfillment(){
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT preparation_lead_minutes,confirmation_lead_minutes,version FROM fulfillment_settings WHERE id=1");ResultSet r=s.executeQuery()){
            if(!r.next())throw new IllegalStateException("Apply migration 007: fulfillment settings are missing");
            return new FulfillmentSettings(r.getInt(1),r.getInt(2),r.getLong(3));
        }catch(SQLException e){throw new RuntimeException("Unable to load fulfillment settings. Check migrations 007 and 008.",e);}
    }
    public FulfillmentSettings saveFulfillment(FulfillmentSettings settings){
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("UPDATE fulfillment_settings SET preparation_lead_minutes=?,confirmation_lead_minutes=?,version=version+1 WHERE id=1 AND version=? RETURNING preparation_lead_minutes,confirmation_lead_minutes,version")){
            s.setInt(1,settings.preparationLeadMinutes());s.setInt(2,settings.confirmationLeadMinutes());s.setLong(3,settings.version());
            try(ResultSet r=s.executeQuery()){
                if(!r.next())throw new IllegalStateException("Fulfillment settings changed. Reload and retry.");
                return new FulfillmentSettings(r.getInt(1),r.getInt(2),r.getLong(3));
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save fulfillment settings",e);}
    }
    public Map<VehicleType,DriverTypeRules> getVehicleRules(){
        try(Connection c=source().getConnection()){return readVehicleRules(c);}catch(SQLException e){throw new RuntimeException("Unable to load vehicle rules. Check migration 007.",e);}
    }
    static Map<VehicleType,DriverTypeRules> readVehicleRules(Connection c)throws SQLException {
        Map<VehicleType,DriverTypeRules> rules=new EnumMap<>(VehicleType.class);
        try(PreparedStatement s=c.prepareStatement("SELECT * FROM driver_type_rules ORDER BY vehicle_type FOR SHARE");ResultSet r=s.executeQuery()){
            while(r.next()){DriverTypeRules value=mapVehicleRule(r);rules.put(value.vehicleType(),value);}
        }
        if(rules.size()!=VehicleType.values().length)throw new SQLException("Vehicle rules are missing. Apply migration 007.");
        return Map.copyOf(rules);
    }
    public DriverTypeRules saveVehicleRule(DriverTypeRules v){
        try(Connection c=source().getConnection()) { return saveVehicleRule(c,v); }
        catch(SQLException e) { throw new RuntimeException("Unable to save vehicle rules",e); }
    }
    public Map<VehicleType,DriverTypeRules> saveVehicleRules(Map<VehicleType,DriverTypeRules> values) {
        if(values.size()!=VehicleType.values().length) throw new IllegalArgumentException("All vehicle rules are required");
        return com.example.smartfooddeliverysystem.repository.connection.JdbcSupport.execute(source(),"Unable to save vehicle rules",c->{
            Map<VehicleType,DriverTypeRules> result=new EnumMap<>(VehicleType.class);
            for(VehicleType type:VehicleType.values()) result.put(type,saveVehicleRule(c,Objects.requireNonNull(values.get(type))));
            return Map.copyOf(result);
        });
    }
    private DriverTypeRules saveVehicleRule(Connection c,DriverTypeRules v)throws SQLException {
        String sql="UPDATE driver_type_rules SET max_delivery_km=?,max_trip_km=?,max_item_units=?,version=version+1 WHERE vehicle_type=? AND version=? RETURNING *";
        try(PreparedStatement s=c.prepareStatement(sql)){
            if(v.maxDeliveryKm()==null)s.setNull(1,Types.DOUBLE);else s.setDouble(1,v.maxDeliveryKm());
            if(v.maxTripKm()==null)s.setNull(2,Types.DOUBLE);else s.setDouble(2,v.maxTripKm());
            s.setInt(3,v.maxItemUnits());s.setString(4,v.vehicleType().name());s.setLong(5,v.version());
            try(ResultSet r=s.executeQuery()){
                if(!r.next())throw new IllegalStateException("Vehicle rules changed. Reload and retry.");
                return mapVehicleRule(r);
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save vehicle rules",e);}
    }
    private static DriverTypeRules mapVehicleRule(ResultSet r)throws SQLException {
        return new DriverTypeRules(VehicleType.valueOf(r.getString("vehicle_type")),(Double)r.getObject("max_delivery_km"),(Double)r.getObject("max_trip_km"),r.getInt("max_item_units"),r.getLong("version"));
    }
    public AssignmentStrategyType getStrategy() {
        try (Connection c=source().getConnection(); PreparedStatement s=c.prepareStatement("SELECT assignment_strategy FROM delivery_settings WHERE id=1"); ResultSet rs=s.executeQuery()) {
            if (!rs.next()) throw new IllegalStateException("Delivery settings missing; apply migration 002");
            return AssignmentStrategyType.valueOf(rs.getString(1));
        } catch (SQLException e) { throw new RuntimeException("Unable to load delivery settings",e); }
    }
    public void setStrategy(AssignmentStrategyType strategy) {
        try (Connection c=source().getConnection(); PreparedStatement s=c.prepareStatement("UPDATE delivery_settings SET assignment_strategy=? WHERE id=1")) {
            s.setString(1,strategy.name());
            if (s.executeUpdate()!=1) throw new IllegalStateException("Delivery settings missing; apply migration 002");
        } catch (SQLException e) { throw new RuntimeException("Unable to save delivery settings",e); }
    }
}
