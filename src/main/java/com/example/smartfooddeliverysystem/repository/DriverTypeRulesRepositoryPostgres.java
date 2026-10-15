package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;
public final class DriverTypeRulesRepositoryPostgres implements DriverTypeRulesRepository {
    private final DataSource source;
    public DriverTypeRulesRepositoryPostgres(){source=null;}
    public DriverTypeRulesRepositoryPostgres(DataSource source){this.source=Objects.requireNonNull(source);}
    private DataSource source(){return source==null?DatabaseConnectionManager.getDataSource():source;}
    public Map<VehicleType,DriverTypeRules> getAll(){
        try(Connection c=source().getConnection()){return readAll(c);}catch(SQLException e){throw new RuntimeException("Unable to load vehicle rules. Check migration 007.",e);}
    }
    static Map<VehicleType,DriverTypeRules> readAll(Connection c)throws SQLException {
        Map<VehicleType,DriverTypeRules> rules=new EnumMap<>(VehicleType.class);
        try(PreparedStatement s=c.prepareStatement("SELECT * FROM driver_type_rules ORDER BY vehicle_type FOR SHARE");ResultSet r=s.executeQuery()){
            while(r.next()){DriverTypeRules value=map(r);rules.put(value.vehicleType(),value);}
        }
        if(rules.size()!=VehicleType.values().length)throw new SQLException("Vehicle rules are missing. Apply migration 007.");
        return Map.copyOf(rules);
    }
    public DriverTypeRules save(DriverTypeRules v){
        String sql="UPDATE driver_type_rules SET max_delivery_km=?,max_trip_km=?,max_item_units=?,version=version+1 WHERE vehicle_type=? AND version=? RETURNING *";
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement(sql)){
            if(v.maxDeliveryKm()==null)s.setNull(1,Types.DOUBLE);else s.setDouble(1,v.maxDeliveryKm());
            if(v.maxTripKm()==null)s.setNull(2,Types.DOUBLE);else s.setDouble(2,v.maxTripKm());
            s.setInt(3,v.maxItemUnits());s.setString(4,v.vehicleType().name());s.setLong(5,v.version());
            try(ResultSet r=s.executeQuery()){
                if(!r.next())throw new IllegalStateException("Vehicle rules changed. Reload and retry.");
                return map(r);
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save vehicle rules",e);}
    }
    private static DriverTypeRules map(ResultSet r)throws SQLException {
        return new DriverTypeRules(VehicleType.valueOf(r.getString("vehicle_type")),(Double)r.getObject("max_delivery_km"),(Double)r.getObject("max_trip_km"),r.getInt("max_item_units"),r.getLong("version"));
    }
}
