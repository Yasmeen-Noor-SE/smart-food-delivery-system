package com.example.smartfooddeliverysystem.presentation.util;

import javafx.scene.control.ToggleButton;

public final class ToggleStyles {

    private static final String BASE =
            "-fx-background-radius: 8; -fx-font-weight: bold; -fx-text-fill: #F5F3EA; -fx-cursor: hand; ";
    private static final String GREEN = "-fx-background-color: #2a7c13;";
    private static final String RED = "-fx-background-color: #b3261e;";

    private ToggleStyles() {
    }

    public static void applyAvailability(ToggleButton toggle) {
        boolean on = toggle.isSelected();
        toggle.setText(on ? "Available" : "Unavailable");
        toggle.setStyle(BASE + (on ? GREEN : RED));
    }

    public static void applyOpenClosed(ToggleButton toggle) {
        boolean on = toggle.isSelected();
        toggle.setText(on ? "Now Open" : "Now Closed");
        toggle.setStyle(BASE + (on ? GREEN : RED));
    }
    public static void applyDriverStatus(ToggleButton toggle,
            com.example.smartfooddeliverysystem.model.driver.DriverStatus status) {
        if (!toggle.getStyleClass().contains("driver-status")) toggle.getStyleClass().add("driver-status");
        toggle.setText(status.name());
        toggle.setSelected(status == com.example.smartfooddeliverysystem.model.driver.DriverStatus.AVAILABLE);
        toggle.setDisable(status == com.example.smartfooddeliverysystem.model.driver.DriverStatus.BUSY);
        for (com.example.smartfooddeliverysystem.model.driver.DriverStatus value
                : com.example.smartfooddeliverysystem.model.driver.DriverStatus.values()) {
            toggle.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass(
                    value.name().toLowerCase(java.util.Locale.ROOT)), value == status);
        }
    }
}