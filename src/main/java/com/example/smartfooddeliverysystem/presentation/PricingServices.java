package com.example.smartfooddeliverysystem.presentation;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.*;

public final class PricingServices {
    private PricingServices(){}
    public static PricingSettingsService settings(){return new PricingSettingsService(new PricingSettingsRepositoryPostgres());}
    public static PromotionService promotions(){return new PromotionService(new PromotionRepositoryPostgres(),new RestaurantRepositoryPostgres(),ApplicationTime.system());}
    public static OrderPricingService orderPricing(){return new OrderPricingService(new PricingSettingsRepositoryPostgres(),promotions(),ApplicationTime.system());}
    public static FulfillmentSettingsService fulfillment(){return new FulfillmentSettingsService(new FulfillmentSettingsRepositoryPostgres(),new DriverTypeRulesRepositoryPostgres());}
}
