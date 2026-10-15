package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.JdbcTimestamps;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.repository.exception.DriverConflictException;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public class DriverRepositoryPostgres implements DriverRepository {
    private final DataSource dataSource;
    public DriverRepositoryPostgres() { this(DatabaseConnectionManager.getDataSource()); }
    public DriverRepositoryPostgres(DataSource dataSource) { this.dataSource = Objects.requireNonNull(dataSource); }
    @Override public Driver create(Driver driver) {
        String sql = "INSERT INTO drivers (full_name,phone_number,latitude,longitude,average_speed_kmh,vehicle_type,status,base_latitude,base_longitude,remaining_range_km) VALUES (?,?,?,?,?,?,?,?,?,?) RETURNING *";
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            bindDetails(s, driver); s.setDouble(8,driver.getBaseLatitude()); s.setDouble(9,driver.getBaseLongitude());
            if(driver.getRemainingRangeKm()==null)s.setNull(10,java.sql.Types.DOUBLE);else s.setDouble(10,driver.getRemainingRangeKm());
            try (ResultSet rs = s.executeQuery()) { rs.next(); return mapRow(rs); }
        } catch (SQLException e) { throw failure(e); }
    }
    @Override public Optional<Driver> findById(Long id) {
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement("SELECT * FROM drivers WHERE id=?")) {
            s.setLong(1, id);
            try (ResultSet rs = s.executeQuery()) { return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty(); }
        } catch (SQLException e) { throw failure(e); }
    }
    @Override public List<Driver> searchActive(String query) {

        return query("SELECT * FROM drivers WHERE is_active AND (strpos(lower(full_name),lower(?))>0 OR strpos(phone_number,?)>0) ORDER BY lower(full_name),id", query);
    }
    @Override public List<Driver> findAvailable() {
        return query("SELECT * FROM drivers WHERE is_active AND status='AVAILABLE' ORDER BY id", null);
    }
    private List<Driver> query(String sql, String search) {
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            if (search != null) { s.setString(1, search); s.setString(2, search); }
            List<Driver> results = new ArrayList<>();
            try (ResultSet rs = s.executeQuery()) { while (rs.next()) results.add(mapRow(rs)); }
            return results;
        } catch (SQLException e) { throw failure(e); }
    }
    @Override public Optional<Driver> update(Driver driver, long expectedVersion) {
        String sql = "UPDATE drivers SET full_name=?,phone_number=?,latitude=?,longitude=?,average_speed_kmh=?,vehicle_type=?,status=?,base_latitude=?,base_longitude=?,version=version+1,updated_at=CURRENT_TIMESTAMP,remaining_range_km=? WHERE id=? AND version=? AND is_active AND status<>'BUSY' RETURNING *";
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            bindDetails(s, driver); s.setDouble(8,driver.getBaseLatitude()); s.setDouble(9,driver.getBaseLongitude());
            if(driver.getRemainingRangeKm()==null)s.setNull(10,java.sql.Types.DOUBLE);else s.setDouble(10,driver.getRemainingRangeKm());
            s.setLong(11,driver.getId());s.setLong(12,expectedVersion);
            try (ResultSet rs = s.executeQuery()) { return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty(); }
        } catch (SQLException e) { throw failure(e); }
    }
    @Override public Optional<Driver> changeAvailability(Long id, long expectedVersion, DriverStatus status) {
        String sql="UPDATE drivers SET latitude=CASE WHEN status='OFFLINE' AND ?='AVAILABLE' THEN base_latitude ELSE latitude END, "
                + "longitude=CASE WHEN status='OFFLINE' AND ?='AVAILABLE' THEN base_longitude ELSE longitude END, "
                + "status=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND version=? AND is_active AND status<>'BUSY' AND (?<>'AVAILABLE' OR vehicle_type<>'ELECTRIC_VEHICLE' OR remaining_range_km>0) RETURNING *";
        try(Connection c=dataSource.getConnection(); PreparedStatement s=c.prepareStatement(sql)) {
            s.setString(1,status.name()); s.setString(2,status.name()); s.setString(3,status.name());
            s.setLong(4,id); s.setLong(5,expectedVersion);
            s.setString(6,status.name());
            try(ResultSet rs=s.executeQuery()) { return rs.next()?Optional.of(mapRow(rs)):Optional.empty(); }
        } catch(SQLException e) { throw failure(e); }
    }
    @Override public boolean deactivate(Long id, long expectedVersion) {
        String sql = "UPDATE drivers SET is_active=FALSE,status='OFFLINE',version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND version=? AND is_active AND status<>'BUSY'";
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, id); s.setLong(2, expectedVersion); return s.executeUpdate() == 1;
        } catch (SQLException e) { throw failure(e); }
    }
    @Override public Optional<Driver> updateRemainingRange(Long id,long version,double range){
        try(Connection c=dataSource.getConnection();PreparedStatement s=c.prepareStatement("UPDATE drivers SET remaining_range_km=?,status='OFFLINE',version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND version=? AND vehicle_type='ELECTRIC_VEHICLE' AND is_active AND status<>'BUSY' RETURNING *")){
            s.setDouble(1,range);s.setLong(2,id);s.setLong(3,version);
            try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(mapRow(r)):Optional.empty();}
        }catch(SQLException e){throw failure(e);}
    }
    private void bindDetails(PreparedStatement s, Driver d) throws SQLException {
        s.setString(1,d.getFullName()); s.setString(2,d.getPhoneNumber()); s.setDouble(3,d.getLatitude());
        s.setDouble(4,d.getLongitude()); s.setDouble(5,d.getAverageSpeedKmh());
        s.setString(6,d.getVehicleType().name()); s.setString(7,d.getStatus().name());
    }
    static Driver mapRow(ResultSet rs) throws SQLException {
        return com.example.smartfooddeliverysystem.model.driver.DriverFactory.create(rs.getLong("id"),rs.getString("full_name"),rs.getString("phone_number"),
                rs.getDouble("latitude"),rs.getDouble("longitude"),rs.getDouble("average_speed_kmh"),
                VehicleType.valueOf(rs.getString("vehicle_type")),DriverStatus.valueOf(rs.getString("status")),
                rs.getBoolean("is_active"),rs.getLong("version"),
                JdbcTimestamps.readInstant(rs, "created_at"),JdbcTimestamps.readInstant(rs, "updated_at"),
                rs.getDouble("base_latitude"),rs.getDouble("base_longitude"),(Double)rs.getObject("remaining_range_km"));
    }
    private RuntimeException failure(SQLException e) {
        if ("23505".equals(e.getSQLState())) return new DriverConflictException("This phone number is already registered", e);
        return new RuntimeException("Driver database operation failed", e);
    }
}
