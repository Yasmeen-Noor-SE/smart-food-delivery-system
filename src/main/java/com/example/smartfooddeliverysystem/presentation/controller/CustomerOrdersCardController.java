package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import java.util.function.Consumer;


public class CustomerOrdersCardController {

    @FXML
    private Label restaurantNameLabel;

    @FXML
    private Label dateLabel;

    @FXML
    private Label totalAmountLabel;

    @FXML
    private Label statusLabel;

    @FXML
    private Button viewDetailsBtn;

    @FXML
    private Button cancelBtn;

    @FXML private Label scheduleLabel;
    @FXML private Label paymentStatusLabel;
    public void setPayment(com.example.smartfooddeliverysystem.model.payment.Payment payment,boolean available){
        com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.badge(paymentStatusLabel,payment,available);
    }
    private Order order;
    private Consumer<Order> onSelectDetailsListener;
    private Consumer<Order> onCancelOrderListener;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { timeDisplay = new TimeDisplay(time); }


    public void setOrderData(Order order, String restaurantName,
                             Consumer<Order> onSelectDetailsListener,
                             Consumer<Order> onCancelOrderListener) {
        this.order = order;
        this.onSelectDetailsListener = onSelectDetailsListener;
        this.onCancelOrderListener = onCancelOrderListener;


        restaurantNameLabel.setText(restaurantName != null ? restaurantName : "Restaurant #" + order.getRestaurantId());

        dateLabel.setText("Placed: "+timeDisplay.orderDate(order.getCreatedAt()));
        boolean scheduled=order.getScheduledFor()!=null;
        scheduleLabel.setVisible(scheduled);scheduleLabel.setManaged(scheduled);
        scheduleLabel.setText(scheduled?"Scheduled · "+timeDisplay.orderDate(order.getScheduledFor()):"");


        totalAmountLabel.setText(String.format("$%.2f", order.getTotalAmount()));


        applyStatusStyle(order.getStatus());
        setPayment(null,false);


        if (order.getStatus() == OrderStatus.PENDING) {
            cancelBtn.setVisible(true);
            cancelBtn.setManaged(true);
        } else {
            cancelBtn.setVisible(false);
            cancelBtn.setManaged(false);
        }
    }


    private void applyStatusStyle(OrderStatus status) {
        statusLabel.setText(status.name());
        statusLabel.setStyle("");

        switch (status) {
            case PENDING:
                statusLabel.setStyle("-fx-background-color: #FFF3CD; -fx-text-fill: #856404; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
            case CONFIRMED:
            case PREPARING:
                statusLabel.setStyle("-fx-background-color: #CCE5FF; -fx-text-fill: #004085; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
            case READY:
            case OUT_FOR_DELIVERY:
                statusLabel.setStyle("-fx-background-color: #D1ECF1; -fx-text-fill: #0C5460; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
            case DELIVERED:
                statusLabel.setStyle("-fx-background-color: #D4EDDA; -fx-text-fill: #155724; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
            case CANCELLED:
                statusLabel.setStyle("-fx-background-color: #F8D7DA; -fx-text-fill: #721C24; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
            default:
                statusLabel.setStyle("-fx-background-color: #E2E3E5; -fx-text-fill: #383D41; -fx-padding: 4px 8px; -fx-background-radius: 4px;");
                break;
        }
    }

    @FXML
    private void handleViewDetails(ActionEvent event) {
        if (onSelectDetailsListener != null) {
            onSelectDetailsListener.accept(order);
        }
    }

    @FXML
    private void handleCancel(ActionEvent event) {

        com.example.smartfooddeliverysystem.presentation.util.OrderDialogs.confirm(cancelBtn,"Cancel this order?",
            "Cancel order #"+order.getId()+"? Only Pending orders can be cancelled.","Cancel order",()->{
                if(onCancelOrderListener!=null)onCancelOrderListener.accept(order);
            });
    }
}
