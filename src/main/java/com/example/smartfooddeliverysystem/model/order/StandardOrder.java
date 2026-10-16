package com.example.smartfooddeliverysystem.model.order;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
public final class StandardOrder extends Order {
    public StandardOrder(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver) {
        super(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
        if(pricing.deliveryType()!=DeliveryType.STANDARD) throw new IllegalArgumentException("StandardOrder requires STANDARD delivery pricing");
    }
    @Override public OrderType getType() { return OrderType.STANDARD; }
    
}
