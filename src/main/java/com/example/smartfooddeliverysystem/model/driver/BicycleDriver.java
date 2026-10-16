package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryRequirements;
public final class BicycleDriver extends Driver {
    public BicycleDriver(DriverSnapshot snapshot){super(snapshot,VehicleType.BICYCLE);}
    @Override protected DriverEligibility assessTrip(DeliveryRequirements trip,DriverTypeRules rules){return distanceLimits(trip,rules);}
    
}
