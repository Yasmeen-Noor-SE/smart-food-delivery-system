package com.example.smartfooddeliverysystem.model;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CartTest {
    private Cart cart;
    @BeforeEach
    void setUp() { cart=new Cart(); }
    private MenuItem item(Long id,Long restaurant,String price) {
        return new MenuItem(id,restaurant,"fried sushi","Description",new BigDecimal(price),null,true,true,Instant.parse("2026-11-04T08:16:00+02:00"));
    }

    @Test
    void testNewCartIsEmpty() {
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
        assertTrue(cart.getItems().isEmpty());
        assertEquals(BigDecimal.ZERO,cart.getTotalAmount());
    }

    @Test
    void testAddItemSetsRestaurantAndQuantity() {
        MenuItem menuItem=item(42L,8L,"18.75");
        cart.addItem(menuItem,2);
        assertFalse(cart.isEmpty());
        assertEquals(8L,cart.getRestaurantId());
        assertSame(menuItem,cart.getItems().get(0).getMenuItem());
        assertEquals(2,cart.getItems().get(0).getQuantity());
    }

    @Test
    void testAddExistingItemCombinesQuantities() {
        MenuItem menuItem=item(42L,8L,"18.75");
        cart.addItem(menuItem,2);
        cart.addItem(menuItem,3);
        assertEquals(1,cart.getItems().size());
        assertEquals(5,cart.getItems().get(0).getQuantity());
    }

    @Test
    void testAddMultipleItemsPreservesOrderAndCalculatesTotal() {
        cart.addItem(item(42L,8L,"18.75"),2);
        cart.addItem(item(73L,8L,"6.40"),3);
        assertEquals(List.of(42L,73L),cart.getItems().stream().map(entry->entry.getMenuItem().getId()).toList());
        assertEquals(new BigDecimal("56.70"),cart.getTotalAmount());
    }

    @Test
    void testAddRejectsNullItem() {
        assertThrows(IllegalArgumentException.class,()->cart.addItem(null,1));
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testAddRejectsMissingItemId() {
        assertThrows(IllegalArgumentException.class,()->cart.addItem(item(null,8L,"14.25"),1));
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testAddRejectsMissingRestaurant() {
        assertThrows(IllegalArgumentException.class,()->cart.addItem(item(42L,null,"14.25"),1));
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testAddRejectsZeroQuantity() {
        assertThrows(IllegalArgumentException.class,()->cart.addItem(item(42L,8L,"14.25"),0));
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testAddRejectsDifferentRestaurantWithoutChangingCart() {
        MenuItem original=item(42L,8L,"14.25");
        cart.addItem(original,2);
        assertThrows(IllegalArgumentException.class,()->cart.addItem(item(73L,15L,"8.50"),1));
        assertEquals(8L,cart.getRestaurantId());
        assertEquals(1,cart.getItems().size());
        assertEquals(new BigDecimal("28.50"),cart.getTotalAmount());
    }

    @Test
    void testAddRejectsOverflowAndPreservesOriginalQuantity() {
        MenuItem menuItem=item(42L,8L,"1");
        cart.addItem(menuItem,Integer.MAX_VALUE);
        var error=assertThrows(IllegalArgumentException.class,()->cart.addItem(menuItem,1));
        assertInstanceOf(ArithmeticException.class,error.getCause());
        assertEquals(Integer.MAX_VALUE,cart.getItems().get(0).getQuantity());
    }

    @Test
    void testUpdateQuantityReplacesQuantityAndRecalculatesTotal() {
        cart.addItem(item(42L,8L,"4.80"),2);
        cart.updateQuantity(42L,3);
        assertEquals(3,cart.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("14.40"),cart.getTotalAmount());
    }

    @Test
    void testUpdateZeroRemovesLastItemAndClearsRestaurant() {
        cart.addItem(item(42L,8L,"14.25"),1);
        cart.updateQuantity(42L,0);
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testUpdateRejectsNegativeQuantityWithoutMutation() {
        cart.addItem(item(42L,8L,"14.25"),2);
        assertThrows(IllegalArgumentException.class,()->cart.updateQuantity(42L,-1));
        assertEquals(2,cart.getItems().get(0).getQuantity());
    }

    @Test
    void testUpdateMissingItemDoesNothing() {
        cart.addItem(item(42L,8L,"14.25"),2);
        cart.updateQuantity(999L,3);
        assertEquals(1,cart.getItems().size());
        assertEquals(2,cart.getItems().get(0).getQuantity());
    }

    @Test
    void testRemoveRetainsRestaurantWhileItemsRemain() {
        cart.addItem(item(42L,8L,"14.25"),1);
        cart.addItem(item(73L,8L,"8.50"),1);
        cart.removeItem(42L);
        assertEquals(8L,cart.getRestaurantId());
        assertEquals(73L,cart.getItems().get(0).getMenuItem().getId());
    }

    @Test
    void testRemoveLastItemAllowsAnotherRestaurant() {
        cart.addItem(item(42L,8L,"14.25"),1);
        cart.removeItem(42L);
        cart.addItem(item(73L,15L,"8.50"),1);
        assertEquals(15L,cart.getRestaurantId());
    }

    @Test
    void testRemoveMissingItemFromEmptyCartIsHarmless() {
        assertDoesNotThrow(()->cart.removeItem(999L));
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
    }

    @Test
    void testClearResetsItemsRestaurantAndTotal() {
        cart.addItem(item(42L,8L,"14.25"),2);
        cart.clear();
        assertTrue(cart.isEmpty());
        assertNull(cart.getRestaurantId());
        assertEquals(BigDecimal.ZERO,cart.getTotalAmount());
    }

    @Test
    void testGetItemsReturnsSeparateList() {
        cart.addItem(item(42L,8L,"14.25"),1);
        cart.getItems().clear();
        assertEquals(1,cart.getItems().size());
    }

    @Test
    void testCartItemRejectsZeroQuantity() {
        Cart.CartItem entry=new Cart.CartItem(item(42L,8L,"14.25"),2);
        assertThrows(IllegalArgumentException.class,()->entry.setQuantity(0));
        assertEquals(2,entry.getQuantity());
    }

}
