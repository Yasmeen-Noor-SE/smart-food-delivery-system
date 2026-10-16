package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class OrderPlacedController {
    @FXML private Label placedOrderLabel,amountDueLabel,scheduleLabel;
    @FXML private Button closeButton;
    public void initializeData(Order order,ApplicationTime time){
        placedOrderLabel.setText("Order #"+order.getId()+" · Pending confirmation");amountDueLabel.setText(PaymentDisplay.money(order.getTotalAmount()));
        boolean scheduled=order.getScheduledFor()!=null;
        scheduleLabel.setText(scheduled?"Requested delivery: "+new TimeDisplay(time).orderDate(order.getScheduledFor())+" · "+time.zone():"");
        scheduleLabel.setVisible(scheduled);scheduleLabel.setManaged(scheduled);
    }
    @FXML private void closeAction(){ModalDialogs.close(closeButton);}
}
