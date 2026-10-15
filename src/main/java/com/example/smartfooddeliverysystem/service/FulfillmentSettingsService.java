package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.user.*;
import java.util.Map;
public final class FulfillmentSettingsService {
    private final FulfillmentSettingsRepository fulfillment;
    private final DriverTypeRulesRepository vehicles;
    public FulfillmentSettingsService(FulfillmentSettingsRepository fulfillment,DriverTypeRulesRepository vehicles){this.fulfillment=java.util.Objects.requireNonNull(fulfillment);this.vehicles=java.util.Objects.requireNonNull(vehicles);}
    public FulfillmentSettings get(User admin){requireAdmin(admin);return fulfillment.get();}
    public FulfillmentSettings save(User admin,FulfillmentSettings settings){requireAdmin(admin);return fulfillment.save(settings);}
    public Map<VehicleType,DriverTypeRules> getVehicleRules(User admin){requireAdmin(admin);return vehicles.getAll();}
    public DriverTypeRules saveVehicleRules(User admin,DriverTypeRules rules){requireAdmin(admin);return vehicles.save(rules);}
    public Map<VehicleType,DriverTypeRules> saveVehicleRules(User admin,Map<VehicleType,DriverTypeRules> rules){
        requireAdmin(admin);
        for(VehicleType type:VehicleType.values())
            if(rules.get(type)==null || rules.get(type).vehicleType()!=type) throw new IllegalArgumentException("Complete all vehicle rules");
        return vehicles.saveAll(Map.copyOf(rules));
    }
    private void requireAdmin(User actor){if(actor==null || actor.getId()==null || !actor.isActive() || actor.getRole()!=Role.ADMIN)throw new IllegalArgumentException("An active admin is required");}
}
