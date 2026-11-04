package com.example.smartfooddeliverysystem.model.order;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;

class ExpressOrderTest {
    private static final Instant NOW=Instant.parse("2026-11-04T09:50:00+02:00");
    private OrderPriceBreakdown bill(OrderType type) {return new OrderPriceBreakdown(new BigDecimal("27.50"),new BigDecimal("4.25"),0.0,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,type==OrderType.EXPRESS?new BigDecimal("4.25"):BigDecimal.ZERO,type,null,true,null);}

    @Test
    void testPreservesSpecificTypeAndPricing() {
        var bill=bill(OrderType.EXPRESS);
        var order=new ExpressOrder(1L,6L,2L,OrderStatus.PENDING,"AL-mreej",32.2168,35.2632,bill,NOW,List.of(),null);
        assertEquals(OrderType.EXPRESS,order.getType());
        assertSame(bill,order.getPricing());
        assertEquals(new BigDecimal("4.25"),order.getExpressSurcharge());
    }

    @Test
    void testRejectsWrongPricingType() {
        assertThrows(IllegalArgumentException.class,()->new ExpressOrder(1L,6L,2L,OrderStatus.PENDING,"AL-mreej",32.2168,35.2632,bill(OrderType.STANDARD),NOW,List.of(),null));
    }
}
