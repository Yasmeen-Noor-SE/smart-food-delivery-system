package com.example.smartfooddeliverysystem.model.driver;
import java.time.Instant;
public final class DriverFactory {
    private DriverFactory(){}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated){return create(id,name,phone,lat,lng,speed,type,status,active,version,created,updated,lat,lng,null);}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated,double baseLat,double baseLng){return create(id,name,phone,lat,lng,speed,type,status,active,version,created,updated,baseLat,baseLng,null);}
    public static Driver create(Long id,String name,String phone,double lat,double lng,double speed,VehicleType type,DriverStatus status,
            boolean active,long version,Instant created,Instant updated,double baseLat,double baseLng,Double range){
        DriverSnapshot s=new DriverSnapshot(id,name,phone,lat,lng,speed,type,status,active,version,created,updated,baseLat,baseLng,range);
        return switch(type){case BICYCLE->new BicycleDriver(s);case MOTORCYCLE->new MotorcycleDriver(s);case CAR->new CarDriver(s);case ELECTRIC_VEHICLE->new ElectricVehicleDriver(s);};
    }
}
