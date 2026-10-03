package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.Role;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.service.CartService;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

public class CustomerCheckoutController {
    @FXML private WebView deliveryMap;
    @FXML private Button processBtn;
    @FXML private TextField deliveryAddress;
    @FXML private Label locationInfo;
    @FXML private Label totalLabel;
    private final CartService cartService = CartService.getInstance();
    // Keep a strong reference: WebEngine holds Java bridge objects weakly.
    private final JavaBridge javaBridge = new JavaBridge();
    private Double latitude;
    private Double longitude;
    private Restaurant restaurant;
    private OrderService orderService;
    private Runnable onBack;
    private Runnable onSuccess;

    @FXML
    public void initialize() {
        processBtn.setDisable(true);
        deliveryAddress.textProperty().addListener((obs, old, value) -> updateProcessButton());
        deliveryMap.getEngine().getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                JSObject window = (JSObject) deliveryMap.getEngine().executeScript("window");
                window.setMember("javaBridge", javaBridge);
            } else if (state == Worker.State.FAILED) {
                locationInfo.setText("Map could not load. Please return and try again.");
            }
        });
        deliveryMap.getEngine().load(getClass().getResource(
                "/com/example/smartfooddeliverysystem/map/map-picker.html").toExternalForm());
    }

    public void initializeData(Restaurant restaurant, OrderService service, Runnable onBack, Runnable onSuccess) {
        this.restaurant = restaurant;
        this.orderService = service;
        this.onBack = onBack;
        this.onSuccess = onSuccess;
        totalLabel.setText("Order total: $" + cartService.getTotalAmount().toPlainString());
    }

    private void updateProcessButton() {
        processBtn.setDisable(latitude == null || longitude == null || deliveryAddress.getText().isBlank());
    }

    public class JavaBridge {
        public void onLocationPicked(double lat, double lng) {
            Platform.runLater(() -> {
                latitude = lat;
                longitude = lng;
                locationInfo.setText(String.format("Selected location: %.6f, %.6f", lat, lng));
                updateProcessButton();
            });
        }
    }

    @FXML
    private void backAction() {
        onBack.run();
    }

    @FXML
    private void processAction() {
        if (latitude == null || longitude == null || deliveryAddress.getText().isBlank()) {
            showAlert(Alert.AlertType.WARNING, "Delivery Address", "Enter your address and select a location on the map.");
            return;
        }
        processBtn.setDisable(true);
        try {
            User user = UserSession.getCurrentUser();
            if (user == null || user.getRole() != Role.CUSTOMER) {
                throw new OrderValidationException("Please log in as a customer to place an order.");
            }
            var order = orderService.placeOrder(user.getId(), restaurant.getId(),
                    deliveryAddress.getText().trim(), latitude, longitude, cartService.toOrderItemRequests());
            cartService.clearCart();
            showAlert(Alert.AlertType.INFORMATION, "Order Placed", "Order #" + order.getId() + " placed successfully. Status: Pending.");
            onSuccess.run();
        } catch (OrderValidationException e) {
            showAlert(Alert.AlertType.WARNING, "Order Validation", e.getMessage());
            updateProcessButton();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Order Failed", "Unable to place the order. Your cart has been kept. Please try again.");
            updateProcessButton();
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
