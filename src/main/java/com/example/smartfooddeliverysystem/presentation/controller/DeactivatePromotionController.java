package com.example.smartfooddeliverysystem.presentation.controller;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
public class DeactivatePromotionController {
    @FXML private Label titleLabel;
    private Runnable close,confirm;
    public void initializeData(String code,Runnable close,Runnable confirm){titleLabel.setText("Pause "+code+"?");this.close=close;this.confirm=confirm;}
    @FXML private void closeAction(){close.run();}
    @FXML private void confirmAction(){close.run();confirm.run();}
}
