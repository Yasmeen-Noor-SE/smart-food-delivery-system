package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.service.CartService;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class CustomerMenuOrderController {

    @FXML private MenuController menuViewController;
    @FXML private SplitPane mainSplitPane;
    @FXML private Label restaurantNameLabel;
    @FXML private Label totalAmountLabel;
    @FXML private VBox orderItemsVBox;
    @FXML private Button orderButton;
    @FXML private Button cancelButton;
    @FXML private Label freeDeliveryOfferLabel;
    private com.example.smartfooddeliverysystem.model.delivery.PricingSettings pricingSettings;

    private final CartService cartService = CartService.getInstance();
    private OrderService orderService;
    private Restaurant currentRestaurant;

    @FXML
    public void initialize() {
        if (mainSplitPane != null && mainSplitPane.getItems().size() > 1) {
            SplitPane.setResizableWithParent(mainSplitPane.getItems().get(1), false);
        }

        if (cancelButton != null) {
            cancelButton.setOnAction(event -> handleCancelOrder());
        }
        if (orderButton != null) {
            orderButton.setOnAction(event -> handlePlaceOrder());
        }

        refreshOrderSummary();
    }

    public void initializeData(Restaurant restaurant) {
        this.currentRestaurant = restaurant;

        if (restaurant != null && restaurantNameLabel != null) {
            restaurantNameLabel.setText(restaurant.getName());
        }

        if (menuViewController != null && restaurant != null) {

            menuViewController.loadMenuForRestaurant(restaurant, (item, quantity) -> refreshOrderSummary());
        }

        refreshOrderSummary();
    }

    public void setOrderService(OrderService orderService) {
        this.orderService = orderService;
        com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(orderService::getPricingSettings,s->{pricingSettings=s;updateOffer();},e->{freeDeliveryOfferLabel.setText("Delivery prices and offers are checked at checkout.");});
    }

    public void refreshOrderSummary() {
        updateOffer();
        if (orderItemsVBox == null) return;

        orderItemsVBox.getChildren().clear();

        if (cartService.isEmpty()) {
            if (restaurantNameLabel != null) restaurantNameLabel.setVisible(false);
            if (totalAmountLabel != null) totalAmountLabel.setVisible(false);
            if (orderButton != null) orderButton.setDisable(true);
            return;
        }

        if (restaurantNameLabel != null) restaurantNameLabel.setVisible(true);
        if (totalAmountLabel != null) totalAmountLabel.setVisible(true);
        if (orderButton != null) orderButton.setDisable(false);

        for (Cart.CartItem item : cartService.getItems()) {
            HBox itemRow = new HBox(10);
            itemRow.setAlignment(Pos.CENTER_LEFT);

            Label itemText = new Label(item.getQuantity() + "x " + item.getMenuItem().getName());
            itemText.setStyle("-fx-font-family: 'Cambria'; -fx-font-size: 14px; -fx-text-fill: #4c5763;");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label subtotalText = new Label(String.format("$%.2f", item.getSubtotal()));
            subtotalText.setStyle("-fx-font-family: 'Cambria'; -fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #4c5763;");

            itemRow.getChildren().addAll(itemText, spacer, subtotalText);
            orderItemsVBox.getChildren().add(itemRow);
        }

        if (totalAmountLabel != null) {
            totalAmountLabel.setText(String.format("$%.2f", cartService.getTotalAmount()));
        }
    }

    private void updateOffer(){
        if(freeDeliveryOfferLabel==null)return;
        if(pricingSettings==null){freeDeliveryOfferLabel.setText("Delivery prices and offers are checked at checkout.");return;}
        if(!pricingSettings.freeDeliveryEnabled()){freeDeliveryOfferLabel.setText("Have a restaurant promo code? Apply it at checkout.");return;}
        var threshold=pricingSettings.freeDeliveryThreshold();var remaining=threshold.subtract(cartService.getTotalAmount());
        freeDeliveryOfferLabel.setText("Free standard delivery on food orders of $"+threshold.toPlainString()+" or more. "
            +(remaining.signum()>0?"Add $"+remaining.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" more to qualify.":"Your basket qualifies!")
            +" Peak and Express surcharges still apply.");
    }

    private void handleCancelOrder() {
        cartService.clearCart();
        refreshOrderSummary();
    }

    private java.util.function.Consumer<Restaurant> onCheckout;

    public void setOnCheckout(java.util.function.Consumer<Restaurant> onCheckout) {
        this.onCheckout = onCheckout;
    }

    private void handlePlaceOrder() {
        if (cartService.isEmpty() || currentRestaurant == null) return;
        try {
            if (orderService == null || onCheckout == null) {
                throw new IllegalStateException("Checkout is not configured");
            }
            orderService.validateMinimumOrderValue(currentRestaurant.getId(), cartService.getTotalAmount());
            onCheckout.accept(currentRestaurant);
        } catch (OrderValidationException e) {
            showAlert(Alert.AlertType.WARNING, "Minimum Order Value", e.getMessage());
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Checkout", "Unable to open checkout. Please try again.");
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
