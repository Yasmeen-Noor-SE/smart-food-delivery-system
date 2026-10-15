package com.example.smartfooddeliverysystem.model.driver;
public record DriverTypeRules(VehicleType vehicleType,Double maxDeliveryKm,Double maxTripKm,int maxItemUnits,long version) {
    public DriverTypeRules {
        java.util.Objects.requireNonNull(vehicleType);
        for(Double limit:new Double[]{maxDeliveryKm,maxTripKm}) if(limit!=null && (!Double.isFinite(limit) || limit<=0))
            throw new IllegalArgumentException("Distance limits must be finite and greater than zero");
        if(maxItemUnits<=0 || version<0) throw new IllegalArgumentException("Invalid capacity or version");
    }
}
