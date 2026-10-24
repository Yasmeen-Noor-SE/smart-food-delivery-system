package com.example.smartfooddeliverysystem.model;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Cart {

    private Long restaurantId;
    private final Map<Long, CartItem> items = new LinkedHashMap<>();

    public void addItem(MenuItem item, int quantity) {
        if (item == null || item.getId() == null || item.getRestaurantId() == null || quantity <= 0)
            throw new IllegalArgumentException("Choose a menu item and a quantity greater than zero.");
        if (restaurantId == null) {
            this.restaurantId = item.getRestaurantId();
        } else if (!restaurantId.equals(item.getRestaurantId())) {
            throw new IllegalArgumentException("Cannot add items from different restaurants to the same order.");
        }

        if (items.containsKey(item.getId())) {
            CartItem existing = items.get(item.getId());
            try { existing.setQuantity(Math.addExact(existing.getQuantity(), quantity)); }
            catch (ArithmeticException error) { throw new IllegalArgumentException("Item quantity is too large.", error); }
        } else {
            items.put(item.getId(), new CartItem(item, quantity));
        }
    }

    public void updateQuantity(Long menuItemId, int quantity) {
        if (quantity < 0) throw new IllegalArgumentException("Quantity cannot be negative.");
        if (!items.containsKey(menuItemId)) return;

        if (quantity <= 0) {
            removeItem(menuItemId);
        } else {
            items.get(menuItemId).setQuantity(quantity);
        }
    }

    public void removeItem(Long menuItemId) {
        items.remove(menuItemId);
        if (items.isEmpty()) {
            restaurantId = null;
        }
    }

    public void clear() {
        items.clear();
        restaurantId = null;
    }

    public BigDecimal getTotalAmount() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : items.values()) {
            total = total.add(item.getSubtotal());
        }
        return total;
    }

    public List<CartItem> getItems() {
        return new ArrayList<>(items.values());
    }

    public Long getRestaurantId() {
        return restaurantId;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public static class CartItem {
        private final MenuItem menuItem;
        private int quantity;

        public CartItem(MenuItem menuItem, int quantity) {
            this.menuItem = java.util.Objects.requireNonNull(menuItem, "A menu item is required.");
            setQuantity(quantity);
        }

        public BigDecimal getSubtotal() {
            return menuItem.getPrice().multiply(BigDecimal.valueOf(quantity));
        }

        public MenuItem getMenuItem() { return menuItem; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) {
            if (quantity <= 0) throw new IllegalArgumentException("Item quantity must be greater than zero.");
            this.quantity = quantity;
        }
    }
}
