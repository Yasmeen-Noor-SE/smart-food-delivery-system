package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.presentation.controller.AuthenticationDialogController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import java.io.IOException;

public final class AuthenticationDialogs {
    private AuthenticationDialogs() { }
    public static void show(Node owner,Alert.AlertType type,String title,String message){
        try{
            FXMLLoader loader=new FXMLLoader(AuthenticationDialogs.class.getResource("/views/AuthenticationDialog.fxml"));
            Parent root=loader.load();loader.<AuthenticationDialogController>getController().initializeData(type,title,message);
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException error){
            Alert alert=new Alert(type,message);alert.setTitle(title);alert.setHeaderText(null);
            if(owner.getScene()!=null)alert.initOwner(owner.getScene().getWindow());alert.showAndWait();
        }
    }
}
