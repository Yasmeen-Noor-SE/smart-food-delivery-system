package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import javax.sql.DataSource;
import java.sql.*;
public final class FulfillmentSettingsRepositoryPostgres implements FulfillmentSettingsRepository {
    private final DataSource source;
    public FulfillmentSettingsRepositoryPostgres(){source=null;}
    public FulfillmentSettingsRepositoryPostgres(DataSource source){this.source=java.util.Objects.requireNonNull(source);}
    private DataSource source(){return source==null?DatabaseConnectionManager.getDataSource():source;}
    public FulfillmentSettings get(){
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("SELECT preparation_lead_minutes,confirmation_lead_minutes,version FROM fulfillment_settings WHERE id=1");ResultSet r=s.executeQuery()){
            if(!r.next())throw new IllegalStateException("Apply migration 007: fulfillment settings are missing");
            return new FulfillmentSettings(r.getInt(1),r.getInt(2),r.getLong(3));
        }catch(SQLException e){throw new RuntimeException("Unable to load fulfillment settings. Check migrations 007 and 008.",e);}
    }
    public FulfillmentSettings save(FulfillmentSettings settings){
        try(Connection c=source().getConnection();PreparedStatement s=c.prepareStatement("UPDATE fulfillment_settings SET preparation_lead_minutes=?,confirmation_lead_minutes=?,version=version+1 WHERE id=1 AND version=? RETURNING preparation_lead_minutes,confirmation_lead_minutes,version")){
            s.setInt(1,settings.preparationLeadMinutes());s.setInt(2,settings.confirmationLeadMinutes());s.setLong(3,settings.version());
            try(ResultSet r=s.executeQuery()){
                if(!r.next())throw new IllegalStateException("Fulfillment settings changed. Reload and retry.");
                return new FulfillmentSettings(r.getInt(1),r.getInt(2),r.getLong(3));
            }
        }catch(SQLException e){throw new RuntimeException("Unable to save fulfillment settings",e);}
    }
}
