package com.example.smartfooddeliverysystem.model.driver;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryRequirements;
import java.time.Instant;
public abstract class Driver {
    private final DriverSnapshot data;
    protected Driver(DriverSnapshot data,VehicleType expected) {
        this.data=java.util.Objects.requireNonNull(data);
        if(data.vehicleType()!=expected) throw new IllegalArgumentException("Vehicle type does not match driver subtype");
    }
    public final DriverEligibility assess(DeliveryRequirements trip,DriverTypeRules rules) {
        java.util.Objects.requireNonNull(trip);java.util.Objects.requireNonNull(rules);
        if(rules.vehicleType()!=getVehicleType()) throw new IllegalArgumentException("Incorrect vehicle rules");
        if(!isAvailable())return DriverEligibility.rejected("Driver is not available");
        if(trip.itemUnits()>rules.maxItemUnits())return DriverEligibility.rejected("Order exceeds vehicle item capacity");
        return assessTrip(trip,rules);
    }
    protected abstract DriverEligibility assessTrip(DeliveryRequirements trip,DriverTypeRules rules);
    protected final DriverEligibility distanceLimits(DeliveryRequirements trip,DriverTypeRules rules) {
        if(rules.maxDeliveryKm()!=null && trip.deliveryKm()>rules.maxDeliveryKm())return DriverEligibility.rejected("Delivery leg exceeds vehicle limit");
        if(rules.maxTripKm()!=null && trip.totalKm()>rules.maxTripKm())return DriverEligibility.rejected("Total trip exceeds vehicle limit");
        return DriverEligibility.accepted();
    }
    public Driver reserve(DeliveryRequirements trip,DriverTypeRules rules,Instant now) {
        DriverEligibility eligibility=assess(trip,rules);
        if(!eligibility.eligible())throw new IllegalArgumentException(eligibility.reason());
        return DriverFactory.create(getId(),getFullName(),getPhoneNumber(),getLatitude(),getLongitude(),getAverageSpeedKmh(),getVehicleType(),
            DriverStatus.BUSY,isActive(),getVersion()+1,getCreatedAt(),now,getBaseLatitude(),getBaseLongitude(),rangeAfterReservation(trip));
    }
    protected Double rangeAfterReservation(DeliveryRequirements trip){return getRemainingRangeKm();}
    public Long getId(){return data.id();}
    public String getFullName(){return data.fullName();}
    public String getPhoneNumber(){return data.phoneNumber();}
    public double getLatitude(){return data.latitude();}
    public double getLongitude(){return data.longitude();}
    public double getAverageSpeedKmh(){return data.averageSpeedKmh();}
    public VehicleType getVehicleType(){return data.vehicleType();}
    public DriverStatus getStatus(){return data.status();}
    public boolean isActive(){return data.active();}
    public boolean isAvailable(){return isActive() && getStatus()==DriverStatus.AVAILABLE;}
    public long getVersion(){return data.version();}
    public Instant getCreatedAt(){return data.createdAt();}
    public Instant getUpdatedAt(){return data.updatedAt();}
    public double getBaseLatitude(){return data.baseLatitude();}
    public double getBaseLongitude(){return data.baseLongitude();}
    public Double getRemainingRangeKm(){return data.remainingRangeKm();}
}
