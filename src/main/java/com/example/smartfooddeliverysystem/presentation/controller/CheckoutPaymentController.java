package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import java.math.BigDecimal;

public class CheckoutPaymentController {
    @FXML private Label checkoutPaymentLabel;
    public void setAmount(BigDecimal amount){
        checkoutPaymentLabel.setText(amount==null?"Nothing is collected now. The final cash amount appears after your delivery price is calculated."
            :"Nothing is collected now. Pay "+PaymentDisplay.money(amount)+" to the driver when your order arrives.");
    }
}
