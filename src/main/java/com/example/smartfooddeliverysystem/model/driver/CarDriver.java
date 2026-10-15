package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryRequirements;
public final class CarDriver extends Driver {
    public CarDriver(DriverSnapshot snapshot){super(snapshot,VehicleType.CAR);}
    @Override protected DriverEligibility assessTrip(DeliveryRequirements trip,DriverTypeRules rules){return distanceLimits(trip,rules);}
    
}
