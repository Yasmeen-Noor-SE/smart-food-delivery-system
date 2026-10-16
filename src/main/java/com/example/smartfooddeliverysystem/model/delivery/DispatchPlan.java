package com.example.smartfooddeliverysystem.model.delivery;
import com.example.smartfooddeliverysystem.model.driver.Driver;
public record DispatchPlan(Long orderId,Driver driver,DeliveryRequirements requirements) {}
