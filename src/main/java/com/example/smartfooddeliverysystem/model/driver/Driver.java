package com.example.smartfooddeliverysystem.model.driver;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import java.time.Instant;
import java.util.Objects;

public abstract class Driver {
    public enum VehicleType {
        BICYCLE("Bicycle"), MOTORCYCLE("Motorcycle"), CAR("Car"), ELECTRIC_VEHICLE("Electric Vehicle");
        private final String displayName;
        VehicleType(String displayName) { this.displayName = displayName; }
        public String getDisplayName() { return displayName; }
    }

    public enum DriverStatus { AVAILABLE, BUSY, OFFLINE }

    private final Long id;
    private final String fullName;
    private final String phoneNumber;
    private final double latitude;
    private final double longitude;
    private final double averageSpeedKmh;
    private final VehicleType vehicleType;
    private final DriverStatus status;
    private final boolean active;
    private final long version;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final double baseLatitude;
    private final double baseLongitude;
    private final Double remainingRangeKm;
    protected Driver(Long id, String fullName, String phoneNumber, double latitude, double longitude, double averageSpeedKmh, VehicleType vehicleType, DriverStatus status, boolean active, long version, Instant createdAt, Instant updatedAt, double baseLatitude, double baseLongitude, Double remainingRangeKm) {
        Objects.requireNonNull(vehicleType);Objects.requireNonNull(status);
        if(remainingRangeKm!=null && (!Double.isFinite(remainingRangeKm) || remainingRangeKm<0))throw new IllegalArgumentException("Invalid remaining range");
        if(vehicleType!=VehicleType.ELECTRIC_VEHICLE && remainingRangeKm!=null)throw new IllegalArgumentException("Only electric vehicles have remaining range");
        this.id=id;
        this.fullName=fullName;
        this.phoneNumber=phoneNumber;
        this.latitude=latitude;
        this.longitude=longitude;
        this.averageSpeedKmh=averageSpeedKmh;
        this.vehicleType=vehicleType;
        this.status=status;
        this.active=active;
        this.version=version;
        this.createdAt=createdAt;
        this.updatedAt=updatedAt;
        this.baseLatitude=baseLatitude;
        this.baseLongitude=baseLongitude;
        this.remainingRangeKm=remainingRangeKm;
    }
    public final boolean canDeliver(DeliveryRequirements trip,DriverTypeRules rules) {
        return rejectionReason(trip,rules)==null;
    }
    private String rejectionReason(DeliveryRequirements trip,DriverTypeRules rules) {
        Objects.requireNonNull(trip);Objects.requireNonNull(rules);
        if(rules.vehicleType()!=getVehicleType())throw new IllegalArgumentException("Incorrect vehicle rules");
        if(!isAvailable())return "Driver is not available";
        if(trip.itemUnits()>rules.maxItemUnits())return "Order exceeds vehicle item capacity";
        return tripRejectionReason(trip,rules);
    }
    protected abstract String tripRejectionReason(DeliveryRequirements trip,DriverTypeRules rules);
    protected final String distanceLimits(DeliveryRequirements trip,DriverTypeRules rules) {
        if(rules.maxDeliveryKm()!=null && trip.deliveryKm()>rules.maxDeliveryKm())return "Delivery leg exceeds vehicle limit";
        if(rules.maxTripKm()!=null && trip.totalKm()>rules.maxTripKm())return "Total trip exceeds vehicle limit";
        return null;
    }
    public Driver reserve(DeliveryRequirements trip,DriverTypeRules rules,Instant now) {
        String reason=rejectionReason(trip,rules);
        if(reason!=null)throw new IllegalArgumentException(reason);
        return create(getId(),getFullName(),getPhoneNumber(),getLatitude(),getLongitude(),getAverageSpeedKmh(),getVehicleType(),
                DriverStatus.BUSY,isActive(),getVersion()+1,getCreatedAt(),now,getBaseLatitude(),getBaseLongitude(),rangeAfterReservation(trip));
    }
    protected Double rangeAfterReservation(DeliveryRequirements trip){return getRemainingRangeKm();}
    public boolean isAvailable(){return isActive() && getStatus()==DriverStatus.AVAILABLE;}
    public Long getId(){return id;}
    public String getFullName(){return fullName;}
    public String getPhoneNumber(){return phoneNumber;}
    public double getLatitude(){return latitude;}
    public double getLongitude(){return longitude;}
    public double getAverageSpeedKmh(){return averageSpeedKmh;}
    public VehicleType getVehicleType(){return vehicleType;}
    public DriverStatus getStatus(){return status;}
    public boolean isActive(){return active;}
    public long getVersion(){return version;}
    public Instant getCreatedAt(){return createdAt;}
    public Instant getUpdatedAt(){return updatedAt;}
    public double getBaseLatitude(){return baseLatitude;}
    public double getBaseLongitude(){return baseLongitude;}
    public Double getRemainingRangeKm(){return remainingRangeKm;}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated){return create(id,name,phone,lat,lng,speed,type,status,active,version,created,updated,lat,lng,null);}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated,double baseLat,double baseLng){return create(id,name,phone,lat,lng,speed,type,status,active,version,created,updated,baseLat,baseLng,null);}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated,double baseLat,double baseLng,Double range){
        Objects.requireNonNull(type);
        return switch(type){case BICYCLE->new BicycleDriver(id,name,phone,lat,lng,speed,status,active,version,created,updated,baseLat,baseLng,range);case MOTORCYCLE->new MotorcycleDriver(id,name,phone,lat,lng,speed,status,active,version,created,updated,baseLat,baseLng,range);case CAR->new CarDriver(id,name,phone,lat,lng,speed,status,active,version,created,updated,baseLat,baseLng,range);case ELECTRIC_VEHICLE->new ElectricVehicleDriver(id,name,phone,lat,lng,speed,status,active,version,created,updated,baseLat,baseLng,range);};
    }
}
