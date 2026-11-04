package com.example.smartfooddeliverysystem.model.order;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class OrderItemTest {

    @Test
    void testPreservesSavedSnapshotAndCalculatesSubtotal() {
        OrderItem item=new OrderItem(1L,2L,3L,"mansaf",new BigDecimal("24.50"),3);
        assertEquals(1L,item.getId());
        assertEquals(2L,item.getOrderId());
        assertEquals(3L,item.getMenuItemId());
        assertEquals("mansaf",item.getItemName());
        assertEquals(new BigDecimal("24.50"),item.getUnitPrice());
        assertEquals(3,item.getQuantity());
        assertEquals(new BigDecimal("73.50"),item.getSubtotal());
    }

    @Test
    void testNewItemHasNoPersistenceIdentity() {
        OrderItem item=new OrderItem(3L,"mansaf",new BigDecimal("32.75"),1);
        assertNull(item.getId());
        assertNull(item.getOrderId());
    }
}
