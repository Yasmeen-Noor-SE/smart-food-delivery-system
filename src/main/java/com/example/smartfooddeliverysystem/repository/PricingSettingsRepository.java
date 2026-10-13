package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
public interface PricingSettingsRepository {
    PricingSettings get();
    PricingSettings save(PricingSettings settings);
}
