package com.example.smartfooddeliverysystem.presentation;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class SceneManager {

    private static Stage primaryStage;

    public static void setStage(Stage stage) {
        primaryStage = stage;
    }

    public static void logout() throws IOException {
        if (primaryStage == null) {
            throw new IllegalStateException("Primary stage has not been set in SceneManager.");
        }
        Parent login = FXMLLoader.load(SceneManager.class.getResource("/views/Login.fxml"));
        UserSession.clear();
        if (primaryStage.getScene() == null) {
            primaryStage.setScene(new Scene(login));
        } else {
            primaryStage.getScene().setRoot(login);
        }
        primaryStage.show();
    }

    public static void loadView(String fxmlFileName) {
        if (primaryStage == null) {
            throw new IllegalStateException("Primary stage has not been set in SceneManager.");
        }

        try {

            String fxmlPath = "/views/" + fxmlFileName + ".fxml";

            FXMLLoader loader = new FXMLLoader(SceneManager.class.getResource(fxmlPath));
            Parent root = loader.load();

            if (primaryStage.getScene() == null) {
                primaryStage.setScene(new Scene(root));
            } else {
                primaryStage.getScene().setRoot(root);
            }

            primaryStage.show();
        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Failed to load view: " + fxmlFileName);
        }
    }
}