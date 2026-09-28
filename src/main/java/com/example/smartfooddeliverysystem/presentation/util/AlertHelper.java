package com.example.smartfooddeliverysystem.presentation.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

public final class AlertHelper {

    private AlertHelper() {
    }

    public static void showError(String title, String content) {
        show(Alert.AlertType.ERROR, title, content);
    }

    public static void showInfo(String title, String content) {
        show(Alert.AlertType.INFORMATION, title, content);
    }

    public static boolean confirm(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        return alert.showAndWait().filter(button -> button == ButtonType.OK).isPresent();
    }

    private static void show(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}