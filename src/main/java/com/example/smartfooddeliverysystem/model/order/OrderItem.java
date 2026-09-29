package com.example.smartfooddeliverysystem.model.order;

import java.math.BigDecimal;

public class OrderItem {

    private Long id;
    private Long orderId;
    private Long menuItemId;
    private String itemName;
    private BigDecimal unitPrice;
    private int quantity;

    public OrderItem(Long id, Long orderId, Long menuItemId, String itemName, BigDecimal unitPrice, int quantity) {
        this.id = id;
        this.orderId = orderId;
        this.menuItemId = menuItemId;
        this.itemName = itemName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public OrderItem(Long menuItemId, String itemName, BigDecimal unitPrice, int quantity) {
        this(null, null, menuItemId, itemName, unitPrice, quantity);
    }

    public BigDecimal getSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Long getMenuItemId() {
        return menuItemId;
    }

    public String getItemName() {
        return itemName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }
}