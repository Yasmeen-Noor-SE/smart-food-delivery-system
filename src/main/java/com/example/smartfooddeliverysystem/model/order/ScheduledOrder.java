package com.example.smartfooddeliverysystem.model.order;
import java.time.Instant;
import java.util.List;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
public final class ScheduledOrder extends Order {
    public ScheduledOrder(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,Instant target,Instant release) {
        super(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
        if(pricing.deliveryType()!=DeliveryType.STANDARD) throw new IllegalArgumentException("Scheduled orders use Standard delivery pricing");
        setSchedule(target,release);
        setConfirmationOpenAt(release.minusSeconds(90 * 60));
    }
    public ScheduledOrder(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,Instant target,Instant release,Instant confirmation) {
        this(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,target,release);
        setConfirmationOpenAt(confirmation);
    }
    @Override public boolean isConfirmationOpen(Instant now) {
        return !java.util.Objects.requireNonNull(now).isBefore(getConfirmationOpenAt());
    }
    @Override public OrderType getType() { return OrderType.SCHEDULED; }
    @Override public boolean isReleased(Instant now) { return !java.util.Objects.requireNonNull(now).isBefore(getPreparationReleaseAt()); }
    @Override public void validatePlacement(Instant now) {
        if(!getScheduledFor().isAfter(now) || getPreparationReleaseAt().isBefore(now))
            throw new IllegalArgumentException("Choose a future delivery time with enough preparation notice");
    }
}
