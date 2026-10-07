package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
public interface DeliverySettingsRepository {
    AssignmentStrategyType getStrategy();
    void setStrategy(AssignmentStrategyType strategy);
}
