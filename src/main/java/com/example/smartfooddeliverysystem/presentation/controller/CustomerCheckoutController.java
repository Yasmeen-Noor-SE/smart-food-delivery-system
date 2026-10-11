package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.Role;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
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
    @FXML private Label subtotalLabel;
    @FXML private Label distanceLabel;
    @FXML private Label deliveryFeeLabel;
    @FXML private Label pricingStatusLabel;
    @FXML private Button refreshPriceBtn;
    @FXML private Button backBtn;
    private final CartService cartService = CartService.getInstance();
    private final JavaBridge javaBridge = new JavaBridge();
    private Double latitude;
    private Double longitude;
    private Restaurant restaurant;
    private OrderService orderService;
    private Runnable onBack;
    private Runnable onSuccess;
    private OrderPriceBreakdown quote;
    private long quoteRevision;
    private boolean placing;
    private boolean active = true;

    @FXML
    public void initialize() {
        processBtn.setDisable(true);
        refreshPriceBtn.setDisable(true);
        processBtn.sceneProperty().addListener((obs, old, scene) -> {
            if (old != null && scene == null) { active = false; quoteRevision++; }
        });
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
        subtotalLabel.setText("Food subtotal: $" + cartService.getTotalAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        updateProcessButton();
    }

    private void updateProcessButton() {
        processBtn.setDisable(!active || placing || quote == null || deliveryAddress.getText().isBlank());
        refreshPriceBtn.setDisable(!active || placing || latitude == null || longitude == null);
    }

    public class JavaBridge {
        public void onLocationPicked(double lat, double lng) {
            Platform.runLater(() -> {
                if (!active || placing) return;
                latitude = lat;
                longitude = lng;
                locationInfo.setText(String.format("Selected location: %.6f, %.6f", lat, lng));
                refreshPriceAction();
            });
        }
    }

    @FXML
    private void backAction() {
        if (placing) return;
        active = false; quoteRevision++;
        onBack.run();
    }

    @FXML private void refreshPriceAction() {
        if (!active || placing || latitude == null || longitude == null || orderService == null) return;
        long revision = ++quoteRevision;
        quote = null;
        deliveryFeeLabel.setText("Delivery fee: calculating...");
        distanceLabel.setText("Delivery distance: calculating...");
        totalLabel.setText("Total: calculating...");
        pricingStatusLabel.setText("Checking current menu prices and delivery location...");
        updateProcessButton();
        double lat = latitude, lng = longitude;
        var requests = cartService.toOrderItemRequests();
        UiTasks.run(() -> orderService.quoteOrder(restaurant.getId(), lat, lng, requests), result -> {
            if (!active || revision != quoteRevision) return;
            quote = result;
            subtotalLabel.setText("Food subtotal: $" + result.foodSubtotal().toPlainString());
            deliveryFeeLabel.setText("Delivery fee: $" + result.deliveryFee().toPlainString());
            distanceLabel.setText(String.format("Delivery distance: %.2f km (straight-line)", result.distanceKm()));
            totalLabel.setText("Total: $" + result.totalAmount().toPlainString());
            pricingStatusLabel.setText("Prices are checked again when you place the order.");
            updateProcessButton();
        }, error -> {
            if (!active || revision != quoteRevision) return;
            deliveryFeeLabel.setText("Delivery fee: unavailable");
            distanceLabel.setText("Delivery distance: unavailable");
            totalLabel.setText("Total: unavailable");
            pricingStatusLabel.setText(error instanceof OrderValidationException ? error.getMessage()
                    : "Could not calculate the price. Click Update price to retry.");
            updateProcessButton();
        });
    }

    @FXML
    private void processAction() {
        if (!active || placing) return;
        if (quote == null || latitude == null || longitude == null || deliveryAddress.getText().isBlank()) {
            showAlert(Alert.AlertType.WARNING, "Delivery Address", "Enter your address and select a location on the map.");
            return;
        }
        User user;
        try {
            user = UserSession.getCurrentUser();
            if (user == null || !user.isActive() || user.getRole() != Role.CUSTOMER) {
                throw new OrderValidationException("Please log in as a customer to place an order.");
            }
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.WARNING, "Order Validation", "Please log in as a customer to place an order.");
            return;
        }
        String address = deliveryAddress.getText().trim();
        double lat = latitude, lng = longitude;
        var requests = cartService.toOrderItemRequests();
        setPlacing(true);
        UiTasks.run(() -> orderService.placeOrder(user.getId(), restaurant.getId(), address, lat, lng, requests), order -> {
            setPlacing(false);
            if (!sameSession(user)) return;
            cartService.clearCart();
            showAlert(Alert.AlertType.INFORMATION, "Order Placed", "Order #" + order.getId()
                    + " placed successfully. Total: $" + order.getTotalAmount().toPlainString() + ". Status: Pending.");
            active = false; quoteRevision++;
            onSuccess.run();
        }, error -> {
            setPlacing(false);
            if (!active || !sameSession(user)) return;
            if (error instanceof OrderValidationException) showAlert(Alert.AlertType.WARNING, "Order Validation", error.getMessage());
            else showAlert(Alert.AlertType.ERROR, "Order Failed", "Unable to place the order. Your cart has been kept. Please try again.");
            refreshPriceAction();
        });
    }

    private void setPlacing(boolean value) {
        placing = value;
        deliveryAddress.setDisable(value); deliveryMap.setDisable(value); backBtn.setDisable(value);
        updateProcessButton();
    }

    private boolean sameSession(User user) {
        try { return UserSession.getCurrentUser() == user; }
        catch (IllegalStateException e) { return false; }
    }

    protected void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
