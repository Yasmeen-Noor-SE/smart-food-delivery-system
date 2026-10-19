package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class AuthenticationDialogController {
    @FXML private Label dialogTitle,dialogMessage;
    @FXML private Button closeButton,doneButton;
    public void initializeData(Alert.AlertType type,String title,String message){
        dialogTitle.setText(title);dialogMessage.setText(message);
        doneButton.setText(type==Alert.AlertType.INFORMATION?"Back to login":"OK");
        if(type==Alert.AlertType.ERROR)dialogTitle.getStyleClass().add("feedback-error");
    }
    @FXML private void closeAction(){ModalDialogs.close(closeButton);}
}
