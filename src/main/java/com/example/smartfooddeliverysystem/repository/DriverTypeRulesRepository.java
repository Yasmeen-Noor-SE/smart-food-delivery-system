package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.driver.*;
import java.util.Map;
public interface DriverTypeRulesRepository {
    Map<VehicleType,DriverTypeRules> getAll();
    DriverTypeRules save(DriverTypeRules rules);
    default Map<VehicleType,DriverTypeRules> saveAll(Map<VehicleType,DriverTypeRules> rules) {
        throw new UnsupportedOperationException("Atomic vehicle-rule updates are not implemented by this repository");
    }
}
