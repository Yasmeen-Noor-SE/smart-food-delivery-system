package com.example.smartfooddeliverysystem.model.order;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
public final class OrderFactory {
    private OrderFactory(){}
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            BigDecimal total,Instant created,List<OrderItem> items) {
        return create(id,customer,restaurant,status,address,lat,lng,total,created,items,null);
    }
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            BigDecimal total,Instant created,List<OrderItem> items,Long driver) {
        return create(id,customer,restaurant,status,address,lat,lng,new OrderPriceBreakdown(total,BigDecimal.ZERO,null),created,items,driver);
    }
    public static Order create(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver) {
        return restore(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,
            pricing.deliveryType()==DeliveryType.EXPRESS?OrderType.EXPRESS:OrderType.STANDARD,null,null,null);
    }
    public static Order restore(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,OrderType type,Instant scheduled,Instant release,Double trip) {
        return restore(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,type,scheduled,release,trip,
            type == OrderType.SCHEDULED && release != null ? release.minusSeconds(90 * 60) : null);
    }
    public static Order restore(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver,OrderType type,Instant scheduled,Instant release,Double trip,Instant confirmation) {
        java.util.Objects.requireNonNull(type,"Order type is required");
        if(type!=OrderType.SCHEDULED && (scheduled!=null || release!=null || confirmation!=null)) throw new IllegalArgumentException("Only Scheduled orders have scheduled times");
        Order order=switch(type) {
            case STANDARD -> new StandardOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
            case EXPRESS -> new ExpressOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
            case SCHEDULED -> new ScheduledOrder(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver,scheduled,release,confirmation);
        };
        order.restoreTripDistance(trip);return order;
    }
}
