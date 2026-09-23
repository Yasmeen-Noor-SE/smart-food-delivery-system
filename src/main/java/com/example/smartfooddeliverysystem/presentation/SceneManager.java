package com.example.smartfooddeliverysystem.presentation;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class SceneManager {

    private static Stage primaryStage;

    // Call this once in HelloApplication.start()
    public static void setStage(Stage stage) {
        primaryStage = stage;
    }

    // Pass only the FXML name (e.g., "Login" or "SignUp")
    public static void loadView(String fxmlFileName) {
        if (primaryStage == null) {
            throw new IllegalStateException("Primary stage has not been set in SceneManager.");
        }

        try {
            // Resolves files inside src/main/resources/views/
            String fxmlPath = "/views/" + fxmlFileName + ".fxml";

            FXMLLoader loader = new FXMLLoader(SceneManager.class.getResource(fxmlPath));
            Parent root = loader.load();

            if (primaryStage.getScene() == null) {
                primaryStage.setScene(new Scene(root));
            } else {
                primaryStage.getScene().setRoot(root); // Switches views without recreating the Stage window
            }

            primaryStage.show();
        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Failed to load view: " + fxmlFileName);
        }
    }
}