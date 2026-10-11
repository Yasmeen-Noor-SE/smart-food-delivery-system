package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryPricingStrategy;
import com.example.smartfooddeliverysystem.model.delivery.DistanceBasedDeliveryPricing;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Properties;

public final class DeliveryPricingConfiguration {
    private DeliveryPricingConfiguration() { }

    public static DeliveryPricingStrategy load() {
        Properties settings = new Properties();
        try (InputStream input = DeliveryPricingConfiguration.class.getResourceAsStream("/delivery-pricing.properties")) {
            if (input == null) throw new IllegalStateException("delivery-pricing.properties not found");
            settings.load(input);
            return new DistanceBasedDeliveryPricing(new BigDecimal(settings.getProperty("delivery.base-fee")),
                    new BigDecimal(settings.getProperty("delivery.rate-per-km")));
        } catch (IOException | IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Invalid delivery pricing configuration", e);
        }
    }
}
