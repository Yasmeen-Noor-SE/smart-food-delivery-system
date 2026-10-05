package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Controller for individual Order Card UI components rendered inside TilePanes.
 */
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

    private Order order;
    private Consumer<Order> onSelectDetailsListener;
    private Consumer<Order> onCancelOrderListener;

    /**
     * Binds order model data to the UI components and sets action listeners.
     */
    public void setOrderData(Order order, String restaurantName,
                             Consumer<Order> onSelectDetailsListener,
                             Consumer<Order> onCancelOrderListener) {
        this.order = order;
        this.onSelectDetailsListener = onSelectDetailsListener;
        this.onCancelOrderListener = onCancelOrderListener;

        // Populate basic information
        restaurantNameLabel.setText(restaurantName != null ? restaurantName : "Restaurant #" + order.getRestaurantId());

        if (order.getCreatedAt() != null) {
            dateLabel.setText(order.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        } else {
            dateLabel.setText("N/A");
        }

        // Format total price
        totalAmountLabel.setText(String.format("$%.2f", order.getTotalAmount()));

        // Apply status formatting and colors
        applyStatusStyle(order.getStatus());

        // Cancel button is only active when order is in PENDING state
        if (order.getStatus() == OrderStatus.PENDING) {
            cancelBtn.setVisible(true);
            cancelBtn.setManaged(true);
        } else {
            cancelBtn.setVisible(false);
            cancelBtn.setManaged(false);
        }
    }

    /**
     * Changes status label text and styling based on order state transitions.
     */
    private void applyStatusStyle(OrderStatus status) {
        statusLabel.setText(status.name());
        statusLabel.setStyle(""); // Reset inline style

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
        // Updated to use AlertHelper.confirm
        boolean isConfirmed = AlertHelper.confirm("Cancel Order",
                "Are you sure you want to cancel order #" + order.getId() + "?");
        if (isConfirmed && onCancelOrderListener != null) {
            onCancelOrderListener.accept(order);
        }
    }
}