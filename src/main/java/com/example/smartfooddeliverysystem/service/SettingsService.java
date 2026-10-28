package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;

import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import java.util.Map;
import java.util.Objects;

public final class SettingsService {
    private final SettingsRepository repository;
    public SettingsService(SettingsRepository repository) { this.repository=Objects.requireNonNull(repository); }
    public PricingSettings getPricing(User admin) { requireAdmin(admin);return repository.getPricing(); }
    public PricingSettings savePricing(User admin,PricingSettings settings) { requireAdmin(admin);return repository.savePricing(Objects.requireNonNull(settings)); }
    public FulfillmentSettings getFulfillment(User admin) { requireAdmin(admin);return repository.getFulfillment(); }
    public FulfillmentSettings saveFulfillment(User admin,FulfillmentSettings settings) { requireAdmin(admin);return repository.saveFulfillment(settings); }
    public Map<VehicleType,DriverTypeRules> getVehicleRules(User admin) { requireAdmin(admin);return repository.getVehicleRules(); }
    public DriverTypeRules saveVehicleRules(User admin,DriverTypeRules rules) { requireAdmin(admin);return repository.saveVehicleRule(rules); }
    public Map<VehicleType,DriverTypeRules> saveVehicleRules(User admin,Map<VehicleType,DriverTypeRules> rules) {
        requireAdmin(admin);
        for(VehicleType type:VehicleType.values())
            if(rules.get(type)==null || rules.get(type).vehicleType()!=type)throw new IllegalArgumentException("Complete all vehicle rules");
        return repository.saveVehicleRules(Map.copyOf(rules));
    }
    private void requireAdmin(User actor) {
        if(actor==null || actor.getId()==null || !actor.isActive() || actor.getRole()!=Role.ADMIN)
            throw new IllegalArgumentException("An active admin is required");
    }
}
