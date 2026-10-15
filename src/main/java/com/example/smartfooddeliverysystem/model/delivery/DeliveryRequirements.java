package com.example.smartfooddeliverysystem.model.delivery;
public record DeliveryRequirements(double pickupKm,double deliveryKm,int itemUnits) {
    public DeliveryRequirements {
        if(!Double.isFinite(pickupKm) || !Double.isFinite(deliveryKm) || !Double.isFinite(pickupKm+deliveryKm) || pickupKm<0 || deliveryKm<0 || itemUnits<0)
            throw new IllegalArgumentException("Invalid delivery requirements");
    }
    public double totalKm(){return pickupKm+deliveryKm;}
}
