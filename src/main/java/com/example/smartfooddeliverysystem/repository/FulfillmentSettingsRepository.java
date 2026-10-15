package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
public interface FulfillmentSettingsRepository {
    FulfillmentSettings get();
    FulfillmentSettings save(FulfillmentSettings settings);
}
