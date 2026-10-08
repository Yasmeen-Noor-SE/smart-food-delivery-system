package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
import java.util.Objects;
public class DeliverySettingsRepositoryPostgres implements DeliverySettingsRepository {
    private final DataSource source;
    public DeliverySettingsRepositoryPostgres() { this(DatabaseConnectionManager.getDataSource()); }
    public DeliverySettingsRepositoryPostgres(DataSource source) { this.source = Objects.requireNonNull(source); }
    public AssignmentStrategyType getStrategy() {
        try (Connection c=source.getConnection(); PreparedStatement s=c.prepareStatement("SELECT assignment_strategy FROM delivery_settings WHERE id=1"); ResultSet rs=s.executeQuery()) {
            if (!rs.next()) throw new IllegalStateException("Delivery settings missing; apply migration 002");
            return AssignmentStrategyType.valueOf(rs.getString(1));
        } catch (SQLException e) { throw new RuntimeException("Unable to load delivery settings",e); }
    }
    public void setStrategy(AssignmentStrategyType strategy) {
        try (Connection c=source.getConnection(); PreparedStatement s=c.prepareStatement("UPDATE delivery_settings SET assignment_strategy=? WHERE id=1")) {
            s.setString(1,strategy.name());
            if (s.executeUpdate()!=1) throw new IllegalStateException("Delivery settings missing; apply migration 002");
        } catch (SQLException e) { throw new RuntimeException("Unable to save delivery settings",e); }
    }
}
