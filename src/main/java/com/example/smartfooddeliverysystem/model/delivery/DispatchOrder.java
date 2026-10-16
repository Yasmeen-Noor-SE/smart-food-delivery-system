package com.example.smartfooddeliverysystem.model.delivery;
import com.example.smartfooddeliverysystem.model.order.OrderType;
import java.time.Instant;
public record DispatchOrder(Long orderId,double restaurantLatitude,double restaurantLongitude,double customerLatitude,
        double customerLongitude,int itemUnits,OrderType type,Instant readyAt,Instant releaseAt) {
    public DispatchOrder {
        java.util.Objects.requireNonNull(orderId);java.util.Objects.requireNonNull(type);java.util.Objects.requireNonNull(readyAt);
        GeoDistance.kilometers(restaurantLatitude,restaurantLongitude,customerLatitude,customerLongitude);
        if(itemUnits<0)throw new IllegalArgumentException("Invalid item count");
        if(type==OrderType.SCHEDULED && releaseAt==null)throw new IllegalArgumentException("Scheduled release time is required");
    }
    public boolean isReleased(Instant now){return releaseAt==null || !now.isBefore(releaseAt);}
    public DeliveryRequirements requirementsFor(com.example.smartfooddeliverysystem.model.driver.Driver driver){
        return new DeliveryRequirements(GeoDistance.kilometers(driver.getLatitude(),driver.getLongitude(),restaurantLatitude,restaurantLongitude),
                GeoDistance.kilometers(restaurantLatitude,restaurantLongitude,customerLatitude,customerLongitude),itemUnits);
    }
}
