package com.example.smartfooddeliverysystem.model.order;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
public final class ExpressOrder extends Order {
    public ExpressOrder(Long id,Long customer,Long restaurant,OrderStatus status,String address,double lat,double lng,
            OrderPriceBreakdown pricing,Instant created,List<OrderItem> items,Long driver) {
        super(id,customer,restaurant,status,address,lat,lng,pricing,created,items,driver);
        if(pricing.deliveryType()!=DeliveryType.EXPRESS) throw new IllegalArgumentException("ExpressOrder requires EXPRESS delivery pricing");
    }
    @Override public OrderType getType() { return OrderType.EXPRESS; }
    public BigDecimal getExpressSurcharge() { return getPricing().expressSurcharge(); }
}
