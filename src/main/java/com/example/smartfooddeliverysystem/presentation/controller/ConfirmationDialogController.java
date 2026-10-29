package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;

public class ConfirmationDialogController {
    @FXML private Label dialogTitle,dialogMessage;
    @FXML private Button submitButton;
    private Runnable confirmed=()->{};
    private boolean accepted;
    public void initializeData(String title,String message,String action,Runnable confirmed) {
        accepted=false;dialogTitle.setText(title);dialogMessage.setText(message);submitButton.setText(action);this.confirmed=confirmed;
    }
    public boolean isConfirmed() { return accepted; }
    @FXML private void closeAction(){ModalDialogs.close(submitButton);}
    @FXML private void submitAction(){accepted=true;closeAction();confirmed.run();}
}
