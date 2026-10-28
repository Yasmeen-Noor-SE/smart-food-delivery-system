package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.payment.Payment.PaymentStatus;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.payment.*;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.function.Consumer;

public class PaymentSummaryController {
    @FXML private VBox paymentPanel,cashRows;
    @FXML private Label paymentTitle,paymentStatusLabel,amountTitle,amountLabel,cashReceivedLabel,changeLabel,paidAtLabel,paymentMessage;
    @FXML private Button viewReceiptButton;
    private Payment payment;
    private boolean receiptButtonAllowed=true;
    public void setReceiptButtonAllowed(boolean allowed){receiptButtonAllowed=allowed;boolean show=allowed&&payment!=null&&payment.status()==PaymentStatus.PAID;viewReceiptButton.setVisible(show);viewReceiptButton.setManaged(show);}
    private Consumer<Payment> onReceipt=ignored->{};
    public void setOnReceipt(Consumer<Payment> action){onReceipt=action;}
    public void hide(){paymentPanel.setVisible(false);paymentPanel.setManaged(false);payment=null;}
    public void display(Order order,Payment value,boolean available,ApplicationTime time){
        show(value,available,time,true);
        if(available && value==null)paymentMessage.setText(order.getStatus()==OrderStatus.DELIVERED
            ?"Payment details were not recorded for this older order. Its payment status is unknown."
            :"No payment record is available for this order. Refresh to retry; collection requires a saved payment record.");
    }
    public void receipt(Payment value,ApplicationTime time){show(value,true,time,false);}
    private void show(Payment value,boolean available,ApplicationTime time,boolean allowReceipt){
        payment=value;paymentPanel.setVisible(true);paymentPanel.setManaged(true);
        PaymentDisplay.badge(paymentStatusLabel,value,available);
        paymentTitle.setText(available && value!=null?"Cash on delivery":"Payment information");
        boolean paid=available && value!=null && value.status()==PaymentStatus.PAID;
        boolean unpaid=available && value!=null && value.status()==PaymentStatus.UNPAID;
        amountTitle.setText(paid?"Order paid":"Amount due");amountLabel.setText(value==null?"":PaymentDisplay.money(value.amountDue()));
        amountTitle.setVisible(paid || unpaid);amountTitle.setManaged(paid || unpaid);amountLabel.setVisible(paid || unpaid);amountLabel.setManaged(paid || unpaid);
        cashRows.setVisible(paid);cashRows.setManaged(paid);viewReceiptButton.setVisible(paid && allowReceipt && receiptButtonAllowed);viewReceiptButton.setManaged(paid && allowReceipt && receiptButtonAllowed);
        if(paid){
            cashReceivedLabel.setText(PaymentDisplay.money(value.cashReceived()));changeLabel.setText(PaymentDisplay.money(value.changeGiven()));
            paidAtLabel.setText("Recorded: "+new TimeDisplay(time).orderDate(value.paidAt())+" · "+time.zone());
        }
        paymentMessage.setText(!available?"Payment information could not be loaded. Refresh orders to retry."
            :value==null?"Payment not recorded."
            :paid?"Cash collection recorded; no online payment was taken."
            :unpaid?"Pay the driver in cash when your order arrives."
            :"Order cancelled before payment. No cash collection is recorded.");
    }
    @FXML private void receiptAction(){if(payment!=null && payment.status()==PaymentStatus.PAID)onReceipt.accept(payment);}
}
