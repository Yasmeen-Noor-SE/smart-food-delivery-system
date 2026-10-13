package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import java.util.function.Consumer;

public class ManagerOrderCardController {
    @FXML private Label orderNumberLabel;
    @FXML private Label orderTotalLabel;
    @FXML private Label deliveryAddress;
    @FXML private Label deliveryExact;
    @FXML private Label placementTime;
    @FXML private Label expressBadge;
    @FXML private Button actionBtn;
    private Order order;
    private Consumer<Order> onAction;
    private Consumer<Order> onDetails;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { timeDisplay = new TimeDisplay(time); }

    public void setData(Order order, Consumer<Order> onAction, Consumer<Order> onDetails) {
        this.order = order;
        this.onAction = onAction;
        this.onDetails = onDetails;
        orderNumberLabel.setText("#" + order.getId());
        boolean express=order.getPricing().deliveryType()==com.example.smartfooddeliverysystem.model.delivery.DeliveryType.EXPRESS;
        expressBadge.setVisible(express);expressBadge.setManaged(express);
        orderTotalLabel.setText("$" + order.getTotalAmount().toPlainString());
        placementTime.setText(timeDisplay.orderDate(order.getCreatedAt()));
        deliveryAddress.setText(order.getDeliveryAddress());
        deliveryExact.setText(String.format("%.6f, %.6f", order.getDeliveryLatitude(), order.getDeliveryLongitude()));
        actionBtn.setVisible(!order.getStatus().isTerminal());
        actionBtn.setManaged(!order.getStatus().isTerminal());
        switch (order.getStatus()) {
            case PENDING: actionBtn.setText("Confirm Order"); break;
            case CONFIRMED: actionBtn.setText("Start Preparing"); break;
            case PREPARING: actionBtn.setText("Mark Ready"); break;
            case READY: actionBtn.setText(order.canRecordPickup()?"Handed to Driver":"Waiting for Driver"); break;
            case OUT_FOR_DELIVERY: actionBtn.setText("Confirm Delivered"); break;
            default: actionBtn.setVisible(false); actionBtn.setManaged(false);
        }
        actionBtn.setDisable(!(order.getStatus().hasManagerAction() || order.canRecordPickup() || order.canRecordDelivery()));
    }
    @FXML private void orderAction() { onAction.accept(order); }
    @FXML private void detailsAction() { onDetails.accept(order); }
}
