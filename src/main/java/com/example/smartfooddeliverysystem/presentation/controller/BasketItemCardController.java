package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import java.util.function.BiConsumer;

public class BasketItemCardController {
    @FXML private Label itemName,itemSubtotal,unitPrice,quantityLabel;
    @FXML private Button addButton,removeButton;
    private Cart.CartItem item;
    private BiConsumer<MenuItem,Integer> changed;
    public void setData(Cart.CartItem item,BiConsumer<MenuItem,Integer> changed){
        this.item=item;this.changed=changed;itemName.setText(item.getMenuItem().getName());itemSubtotal.setText(CustomerBrowseDisplay.money(item.getSubtotal()));
        unitPrice.setText(CustomerBrowseDisplay.money(item.getMenuItem().getPrice())+" each");quantityLabel.setText(Integer.toString(item.getQuantity()));
        addButton.setDisable(item.getQuantity()==Integer.MAX_VALUE);addButton.setAccessibleText("Increase quantity of "+item.getMenuItem().getName());removeButton.setAccessibleText("Decrease quantity of "+item.getMenuItem().getName());
    }
    @FXML private void addAction(){if(!addButton.isDisabled())changed.accept(item.getMenuItem(),item.getQuantity()+1);}
    @FXML private void removeAction(){changed.accept(item.getMenuItem(),Math.max(0,item.getQuantity()-1));}
}
