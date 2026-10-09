package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

public class NotificationCardController {
    @FXML private VBox notificationCard;
    @FXML private Label titleLabel;
    @FXML private Label messageLabel;
    @FXML private Label timeLabel;
    @FXML private Label statusLabel;
    @FXML private Label orderLabel;
    @FXML private Label readLabel;
    @FXML private Circle unreadDot;
    @FXML private Hyperlink markReadLink;
    @FXML private Hyperlink viewOrderLink;
    private boolean read;
    private Runnable onRead;
    private Runnable onViewOrder;

    public void setData(String title, String message, String time, String status, Long orderId,
                        boolean read, Runnable onRead, Runnable onViewOrder) {
        titleLabel.setText(title);
        messageLabel.setText(message);
        timeLabel.setText(time);
        statusLabel.setText(status);
        orderLabel.setText(orderId == null ? "Order unavailable" : "Order #" + orderId);
        viewOrderLink.setDisable(orderId == null);
        this.onRead = onRead;
        this.onViewOrder = onViewOrder;
        notificationCard.pseudoClassStateChanged(PseudoClass.getPseudoClass("cancelled"), "CANCELLED".equals(status));
        notificationCard.pseudoClassStateChanged(PseudoClass.getPseudoClass("out-for-delivery"), "OUT FOR DELIVERY".equals(status));
        setRead(read);
    }
    public boolean isRead() { return read; }
    public void setRead(boolean read) {
        this.read = read;
        notificationCard.pseudoClassStateChanged(PseudoClass.getPseudoClass("read"), read);
        unreadDot.setVisible(!read);
        unreadDot.setManaged(!read);
        markReadLink.setVisible(!read);
        markReadLink.setManaged(!read);
        readLabel.setVisible(read);
        readLabel.setManaged(read);
    }
    @FXML private void handleMarkAsRead() {
        if (!read) {
            if (onRead != null) onRead.run();
        }
    }
    @FXML private void handleViewOrder() {
        viewOrderLink.setVisited(false);
        if (onViewOrder != null) onViewOrder.run();
    }
}
