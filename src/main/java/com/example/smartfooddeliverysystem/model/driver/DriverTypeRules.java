package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
public record DriverTypeRules(VehicleType vehicleType,Double maxDeliveryKm,Double maxTripKm,int maxItemUnits,long version) {
    public DriverTypeRules {
        java.util.Objects.requireNonNull(vehicleType);
        if((vehicleType==VehicleType.BICYCLE || vehicleType==VehicleType.MOTORCYCLE) && maxDeliveryKm==null)
            throw new IllegalArgumentException("Bicycles and motorcycles require a delivery-distance limit");
        for(Double limit:new Double[]{maxDeliveryKm,maxTripKm}) if(limit!=null && (!Double.isFinite(limit) || limit<=0))
            throw new IllegalArgumentException("Distance limits must be finite and greater than zero");
        if(maxItemUnits<=0 || version<0) throw new IllegalArgumentException("Invalid capacity or version");
    }
}
