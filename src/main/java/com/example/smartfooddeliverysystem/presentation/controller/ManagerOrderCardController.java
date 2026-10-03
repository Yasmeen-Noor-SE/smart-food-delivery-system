package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

public class ManagerOrderCardController {
    @FXML private Label OrderNum;
    @FXML private Label OrderTotal;
    @FXML private Label deliveryAddress;
    @FXML private Label deliveryExact;
    @FXML private Label placementTime;
    @FXML private Button confirmBtn;
    private Order order;
    private Consumer<Order> onConfirm;
    private Consumer<Order> onDetails;

    public void setData(Order order, Consumer<Order> onConfirm, Consumer<Order> onDetails) {
        this.order = order;
        this.onConfirm = onConfirm;
        this.onDetails = onDetails;
        OrderNum.setText("#" + order.getId());
        OrderTotal.setText("$" + order.getTotalAmount().toPlainString());
        placementTime.setText(order.getCreatedAt() == null ? "" :
                order.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        deliveryAddress.setText(order.getDeliveryAddress());
        deliveryExact.setText(String.format("%.6f, %.6f", order.getDeliveryLatitude(), order.getDeliveryLongitude()));
        confirmBtn.setDisable(!order.canConfirm());
    }
    @FXML private void confirmAction() { onConfirm.accept(order); }
    @FXML private void detailsAction() { onDetails.accept(order); }
}
