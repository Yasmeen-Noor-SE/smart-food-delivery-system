package com.example.smartfooddeliverysystem.service.dto;

public class OrderItemRequest {

    private final Long menuItemId;
    private final int quantity;

    public OrderItemRequest(Long menuItemId, int quantity) {
        this.menuItemId = menuItemId;
        this.quantity = quantity;
    }

    public Long getMenuItemId() {
        return menuItemId;
    }

    public int getQuantity() {
        return quantity;
    }
}