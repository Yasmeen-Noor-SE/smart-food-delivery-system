package com.example.smartfooddeliverysystem.service.dto;

import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;

class OrderPlacementRequestTest {
    private static final Instant NOW=Instant.parse("2026-11-05T11:45:00+02:00");

    @Test
    void testRejectsMissingSchedule() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new OrderPlacementRequest(1L,"Faisal Street",0,0,List.of(),OrderType.SCHEDULED,null,null,null));
    }

    @Test
    void testRejectsUnexpectedSchedule() throws Exception {
        assertThrows(IllegalArgumentException.class,()->new OrderPlacementRequest(1L,"Faisal Street",0,0,List.of(),OrderType.STANDARD,NOW,null,null));
    }

    @Test
    void testAcceptsStandard() throws Exception {
        var value=new OrderPlacementRequest(1L,"Faisal Street",31,35,null,OrderType.STANDARD,null,"SAVE",null);
        assertEquals(OrderType.STANDARD,value.orderType());
        assertNull(value.items());
    }

    @Test
    void testAcceptsExpress() throws Exception {
        var value=new OrderPlacementRequest(1L,"Faisal Street",31,35,null,OrderType.EXPRESS,null,"SAVE",null);
        assertEquals(OrderType.EXPRESS,value.orderType());
        assertNull(value.items());
    }

    @Test
    void testAcceptsScheduled() throws Exception {
        var value=new OrderPlacementRequest(1L,"Faisal Street",31,35,null,OrderType.SCHEDULED,NOW,"SAVE",null);
        assertEquals(OrderType.SCHEDULED,value.orderType());
        assertNull(value.items());
    }

    @Test
    void testDefensivelyCopiesItemList() throws Exception {
        List<OrderItemRequest> source=new ArrayList<>();
        source.add(new OrderItemRequest(10L,2));
        var value=new OrderPlacementRequest(1L,"Faisal Street",0,0,source,OrderType.STANDARD,null,null,null);
        source.clear();
        assertEquals(1,value.items().size());
        assertThrows(UnsupportedOperationException.class,()->value.items().clear());
    }
}
