package com.example.smartfooddeliverysystem.model;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Cart {

    private Long restaurantId;
    private final Map<Long, CartItem> items = new LinkedHashMap<>();

    public void addItem(MenuItem item, int quantity) {
        if (restaurantId == null) {
            this.restaurantId = item.getRestaurantId();
        } else if (!restaurantId.equals(item.getRestaurantId())) {
            throw new IllegalArgumentException("Cannot add items from different restaurants to the same order.");
        }

        if (items.containsKey(item.getId())) {
            CartItem existing = items.get(item.getId());
            existing.setQuantity(existing.getQuantity() + quantity);
        } else {
            items.put(item.getId(), new CartItem(item, quantity));
        }
    }

    public void updateQuantity(Long menuItemId, int quantity) {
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

    public List<OrderItemRequest> toOrderItemRequests() {
        List<OrderItemRequest> requests = new ArrayList<>();
        for (CartItem item : items.values()) {
            requests.add(new OrderItemRequest(item.getMenuItem().getId(), item.getQuantity()));
        }
        return requests;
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
            this.menuItem = menuItem;
            this.quantity = quantity;
        }

        public BigDecimal getSubtotal() {
            return menuItem.getPrice().multiply(BigDecimal.valueOf(quantity));
        }

        public MenuItem getMenuItem() { return menuItem; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }
}