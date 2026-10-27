package com.example.smartfooddeliverysystem.service.dto;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.*;
import java.time.Instant;
import java.util.List;
public record OrderPlacementRequest(Long restaurantId,String deliveryAddress,double latitude,double longitude,
        List<OrderItemRequest> items,OrderType orderType,Instant scheduledFor,String promoCode,OrderPriceBreakdown confirmedQuote) {
    public OrderPlacementRequest {
        java.util.Objects.requireNonNull(orderType,"Choose an order type");
        if(items!=null)items=List.copyOf(items);
        if(orderType==OrderType.SCHEDULED && scheduledFor==null)throw new IllegalArgumentException("Scheduled delivery time is required");
        if(orderType!=OrderType.SCHEDULED && scheduledFor!=null)throw new IllegalArgumentException("Only Scheduled orders accept a delivery time");
    }
}
