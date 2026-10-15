package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryRequirements;
public final class ElectricVehicleDriver extends Driver {
    public ElectricVehicleDriver(DriverSnapshot snapshot){super(snapshot,VehicleType.ELECTRIC_VEHICLE);}
    @Override protected DriverEligibility assessTrip(DeliveryRequirements trip,DriverTypeRules rules){DriverEligibility limits=distanceLimits(trip,rules);
        if(!limits.eligible())return limits;
        if(getRemainingRangeKm()==null)return DriverEligibility.rejected("Remaining EV range is unknown");
        return getRemainingRangeKm()>=trip.totalKm()?DriverEligibility.accepted():DriverEligibility.rejected("Insufficient EV range");}
    @Override protected Double rangeAfterReservation(DeliveryRequirements trip){return Math.max(0,getRemainingRangeKm()-trip.totalKm());}
}
