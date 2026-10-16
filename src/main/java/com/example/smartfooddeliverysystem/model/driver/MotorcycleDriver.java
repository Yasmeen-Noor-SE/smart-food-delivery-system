package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryRequirements;
public final class MotorcycleDriver extends Driver {
    public MotorcycleDriver(DriverSnapshot snapshot){super(snapshot,VehicleType.MOTORCYCLE);}
    @Override protected DriverEligibility assessTrip(DeliveryRequirements trip,DriverTypeRules rules){return distanceLimits(trip,rules);}
    
}
