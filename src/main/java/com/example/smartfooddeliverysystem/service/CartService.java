package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;

import java.math.BigDecimal;
import java.util.List;

public class CartService {

    private static CartService instance;
    private final Cart cart;

    public CartService() {
        this.cart = new Cart();
    }

    public static synchronized CartService getInstance() {
        if (instance == null) {
            instance = new CartService();
        }
        return instance;
    }

    public void addItem(MenuItem item, int quantity) {
        cart.addItem(item, quantity);
    }

    public void updateQuantity(Long menuItemId, int quantity) {
        if (menuItemId == null) return;
        cart.updateQuantity(menuItemId, quantity);
    }

    public void removeItem(Long menuItemId) {
        if (menuItemId == null) return;
        cart.removeItem(menuItemId);
    }

    public void clearCart() {
        cart.clear();
    }

    public BigDecimal getTotalAmount() {
        return cart.getTotalAmount();
    }

    public List<Cart.CartItem> getItems() {
        return cart.getItems();
    }

    public List<OrderItemRequest> toOrderItemRequests() {
        return cart.getItems().stream()
                .map(item -> new OrderItemRequest(item.getMenuItem().getId(), item.getQuantity()))
                .collect(java.util.stream.Collectors.toList());
    }

    public Long getRestaurantId() {
        return cart.getRestaurantId();
    }

    public boolean isEmpty() {
        return cart.isEmpty();
    }

    public Cart getCart() {
        return cart;
    }
}
