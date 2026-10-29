package com.example.smartfooddeliverysystem.presentation;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class SceneManager {

    private static SceneManager instance;

    private SceneManager() { }

    public static synchronized SceneManager getInstance() {
        if (instance == null) instance = new SceneManager();
        return instance;
    }

    private Stage primaryStage;

    public void setStage(Stage stage) {
        primaryStage = stage;
    }

    public void logout() throws IOException {
        if (primaryStage == null) {
            throw new IllegalStateException("Primary stage has not been set in SceneManager.");
        }
        Parent login = FXMLLoader.load(SceneManager.class.getResource("/views/Login.fxml"));
        UserSession.getInstance().clear();
        if (primaryStage.getScene() == null) {
            primaryStage.setScene(new Scene(login));
        } else {
            primaryStage.getScene().setRoot(login);
        }
        primaryStage.show();
    }

    public void loadView(String fxmlFileName) {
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
            throw new java.io.UncheckedIOException("Failed to load view: " + fxmlFileName,e);
        }
    }
}
