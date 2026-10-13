package com.example.smartfooddeliverysystem.model.order;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class ExpressOrder extends Order {
    public ExpressOrder(Long id, Long customerId, Long restaurantId, OrderStatus status,
                        String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                        BigDecimal totalAmount, Instant createdAt, List<OrderItem> items) {
        super(id, customerId, restaurantId, status, deliveryAddress, deliveryLatitude, deliveryLongitude, totalAmount, createdAt, items);
    }
    public ExpressOrder(Long id, Long customerId, Long restaurantId, OrderStatus status,
                        String deliveryAddress, double deliveryLatitude, double deliveryLongitude,
                        OrderPriceBreakdown pricing, Instant createdAt, List<OrderItem> items, Long driverId) {
        super(id, customerId, restaurantId, status, deliveryAddress, deliveryLatitude, deliveryLongitude, pricing, createdAt, items, driverId);

        // Ensure that this order is explicitly marked as EXPRESS in its pricing breakdown
        if (pricing != null && pricing.deliveryType() != DeliveryType.EXPRESS) {
            throw new IllegalArgumentException("ExpressOrder must have an EXPRESS delivery type in its pricing breakdown");
        }
    }

    public BigDecimal getExpressSurcharge() {
        return getPricing() != null ? getPricing().expressSurcharge() : BigDecimal.ZERO;
    }


}
