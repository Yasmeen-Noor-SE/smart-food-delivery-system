package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.driver.*;
import java.util.Map;
public interface DriverTypeRulesRepository {
    Map<VehicleType,DriverTypeRules> getAll();
    DriverTypeRules save(DriverTypeRules rules);
}
