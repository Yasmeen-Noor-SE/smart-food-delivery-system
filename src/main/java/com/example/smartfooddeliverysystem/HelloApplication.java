package com.example.smartfooddeliverysystem;

import com.example.smartfooddeliverysystem.presentation.SceneManager;
import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        stage.setTitle("FoodAO");
        stage.getIcons().add(new Image(HelloApplication.class.getResourceAsStream("/Images/FoodAO-window-icon.png")));
        new SceneManager(stage).loadView("Login");
        com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(
                () -> com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().delivery().recoverWaitingOrders(),
                warning -> {
                    if(warning!=null) {
                        javafx.scene.control.Alert alert=new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,warning);
                        alert.setHeaderText("Delivery queue recovery"); alert.initOwner(stage); alert.showAndWait();
                    }
                }, error -> {
                    javafx.scene.control.Alert alert=new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                            "Delivery recovery could not start. Check the database migration and retry from the Drivers or Orders page.");
                    alert.setHeaderText("Delivery queue recovery"); alert.initOwner(stage); alert.showAndWait();
                });
    }
}








