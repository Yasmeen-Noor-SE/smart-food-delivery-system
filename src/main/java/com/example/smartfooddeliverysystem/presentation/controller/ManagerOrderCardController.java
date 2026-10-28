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
    @FXML private Label scheduleLabel;
    private ApplicationTime time=ApplicationTime.system();
    @FXML private Label paymentStatusLabel;
    public void setPayment(com.example.smartfooddeliverysystem.model.payment.Payment payment,boolean available){
        com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.badge(paymentStatusLabel,payment,available);
        if(order!=null && order.getStatus()==com.example.smartfooddeliverysystem.model.order.Order.OrderStatus.OUT_FOR_DELIVERY)
            actionBtn.setDisable(!order.canRecordDelivery() || !available || payment==null || payment.status()!=com.example.smartfooddeliverysystem.model.payment.Payment.PaymentStatus.UNPAID);
    }
    private Order order;
    private Consumer<Order> onAction;
    private Consumer<Order> onDetails;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { this.time=time;timeDisplay = new TimeDisplay(time); }

    public void setData(Order order, Consumer<Order> onAction, Consumer<Order> onDetails) {
        this.order = order;
        this.onAction = onAction;
        this.onDetails = onDetails;
        orderNumberLabel.setText("#" + order.getId());
        boolean express=order.getPricing().deliveryType()==com.example.smartfooddeliverysystem.model.order.Order.OrderType.EXPRESS;
        boolean scheduled=order.getType()==com.example.smartfooddeliverysystem.model.order.Order.OrderType.SCHEDULED;
        expressBadge.setText(scheduled?"Scheduled":express?"Express":"Standard");expressBadge.setVisible(true);expressBadge.setManaged(true);
        scheduleLabel.setVisible(scheduled);scheduleLabel.setManaged(scheduled);
        scheduleLabel.setText(scheduled?"Requested: "+timeDisplay.orderDate(order.getScheduledFor()):"");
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
            case OUT_FOR_DELIVERY: actionBtn.setText("Collect cash"); break;
            default: actionBtn.setVisible(false); actionBtn.setManaged(false);
        }
        actionBtn.setDisable(!(order.isManagerActionOpen(time.now()) || order.canRecordPickup() || order.canRecordDelivery()));
        setPayment(null,false);
        if(order.getStatus().hasManagerAction() && !order.isManagerActionOpen(time.now())) {
            boolean pending=order.getStatus()==com.example.smartfooddeliverysystem.model.order.Order.OrderStatus.PENDING;
            actionBtn.setText(pending?"Not open yet":"Preparation locked");
            scheduleLabel.setText(scheduleLabel.getText()+"\n"+(pending?"Confirm from: ":"Prepare from: ")+
                    timeDisplay.orderDate(pending?order.getConfirmationOpenAt():order.getPreparationReleaseAt()));
        }
    }
    public String getActionText(){return actionBtn.getText();}
    public boolean isActionDisabled(){return actionBtn.isDisabled();}
    public boolean isActionVisible(){return actionBtn.isVisible();}
    @FXML private void orderAction() { onAction.accept(order); }
    @FXML private void detailsAction() { onDetails.accept(order); }
}
