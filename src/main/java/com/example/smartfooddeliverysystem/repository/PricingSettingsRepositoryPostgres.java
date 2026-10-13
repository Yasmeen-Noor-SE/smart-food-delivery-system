package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalTime;

public final class PricingSettingsRepositoryPostgres implements PricingSettingsRepository {
    private final DataSource source;
    public PricingSettingsRepositoryPostgres() { source=null; }
    public PricingSettingsRepositoryPostgres(DataSource source) { this.source=java.util.Objects.requireNonNull(source); }
    private DataSource source() { return source==null?DatabaseConnectionManager.getDataSource():source; }
    public PricingSettings get() {
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT * FROM pricing_settings WHERE id=1");ResultSet r=s.executeQuery()) {
            if(!r.next()) throw new IllegalStateException("Pricing settings are missing. Apply migration 006.");
            return map(r);
        }catch(SQLException e){throw new RuntimeException("Unable to load pricing settings. Check migration 006.",e);}
    }
    public PricingSettings save(PricingSettings v) {
        String sql="UPDATE pricing_settings SET base_fee=?,rate_per_km=?,peak_enabled=?,peak_start=?,peak_end=?,peak_multiplier=?,express_enabled=?,express_surcharge=?,free_delivery_enabled=?,free_delivery_threshold=?,version=version+1 WHERE id=1 AND version=? RETURNING *";
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement(sql)) {
            s.setBigDecimal(1,v.baseFee());s.setBigDecimal(2,v.ratePerKm());s.setBoolean(3,v.peakEnabled());
            s.setObject(4,v.peakStart());s.setObject(5,v.peakEnd());s.setBigDecimal(6,v.peakMultiplier());
            s.setBoolean(7,v.expressEnabled());s.setBigDecimal(8,v.expressSurcharge());
            s.setBoolean(9,v.freeDeliveryEnabled());s.setBigDecimal(10,v.freeDeliveryThreshold());s.setLong(11,v.version());
            try(ResultSet r=s.executeQuery()) {
                if(!r.next()) throw new IllegalStateException("Settings changed elsewhere. Reload before saving.");
                return map(r);
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save pricing settings",e);}
    }
    private PricingSettings map(ResultSet r)throws SQLException {
        return new PricingSettings(r.getBigDecimal("base_fee"),r.getBigDecimal("rate_per_km"),r.getBoolean("peak_enabled"),
                r.getObject("peak_start",LocalTime.class),r.getObject("peak_end",LocalTime.class),r.getBigDecimal("peak_multiplier"),
                r.getBoolean("express_enabled"),r.getBigDecimal("express_surcharge"),r.getBoolean("free_delivery_enabled"),
                r.getBigDecimal("free_delivery_threshold"),r.getLong("version"));
    }
}
