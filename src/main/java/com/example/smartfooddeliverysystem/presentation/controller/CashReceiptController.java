package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class CashReceiptController {
    @FXML private Label receiptOrderLabel,receiptWarning;
    @FXML private PaymentSummaryController summaryController;
    @FXML private Button closeButton;
    public void initializeData(Payment payment,ApplicationTime time,String warning){
        receiptOrderLabel.setText("Order #"+payment.orderId());summaryController.receipt(payment,time);
        receiptWarning.setText(warning==null?"":warning);receiptWarning.setVisible(warning!=null);receiptWarning.setManaged(warning!=null);
    }
    @FXML private void closeAction(){ModalDialogs.close(closeButton);}
}
