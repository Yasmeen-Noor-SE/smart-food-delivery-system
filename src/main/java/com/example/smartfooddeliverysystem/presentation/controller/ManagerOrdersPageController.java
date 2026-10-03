package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.web.WebView;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class ManagerOrdersPageController {
    @FXML private WebView addressMapView;
    @FXML private Label exactLoaction;
    @FXML private Label noOrdersPlace;
    @FXML private VBox orderContainer;
    @FXML private VBox orderDetailsBox;
    @FXML private Label orderDetailsplace;
    @FXML private Label orderTotal;
    @FXML private Label orderNumber;
    @FXML private Label readableLocation;
    @FXML private GridPane OrderItemInfo;
    @FXML private Button refreshBtn;
    private OrderService orderService;
    private User manager;
    private Order selectedOrder;
    private boolean mapReady;
    private boolean busy;

    @FXML public void initialize() {
        clearDetails();
        setShown(noOrdersPlace, false);
        addressMapView.getEngine().getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            mapReady = state == Worker.State.SUCCEEDED;
            if (mapReady) showMap();
        });
        addressMapView.getEngine().load(getClass().getResource(
                "/com/example/smartfooddeliverysystem/map/map-viewer.html").toExternalForm());
    }
    public void initializeData(OrderService service, User manager) {
        this.orderService = service;
        this.manager = manager;
        refreshAction();
    }
    @FXML private void refreshAction() {
        if (busy || orderService == null) return;
        runAsync(() -> orderService.getManagerPendingOrders(manager), this::renderOrders, false);
    }
    private void renderOrders(List<Order> orders) {
        try {
            java.util.ArrayList<Parent> cards = new java.util.ArrayList<>();
            for (Order order : orders) {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ManagerOrderCard.fxml"));
                Parent card = loader.load();
                ManagerOrderCardController controller = loader.getController();
                controller.setData(order, this::confirmOrder, this::showDetails);
                cards.add(card);
            }
            orderContainer.getChildren().setAll(cards);
            noOrdersPlace.setText("No pending orders at the moment");
            setShown(noOrdersPlace, orders.isEmpty());
            if (selectedOrder != null) {
                Long selectedId = selectedOrder.getId();
                orders.stream().filter(order -> order.getId().equals(selectedId)).findFirst()
                        .ifPresentOrElse(this::showDetails, this::clearDetails);
            }
        } catch (IOException e) {
            showError("Unable to display orders. Please refresh.");
        }
    }
    private void confirmOrder(Order order) {
        if (busy) return;
        runAsync(() -> { orderService.confirmOrder(order.getId(), manager); return null; },
                ignored -> {
                    if (selectedOrder != null && selectedOrder.getId().equals(order.getId())) clearDetails();
                    refreshAction();
                }, true);
    }
    private void showDetails(Order order) {
        selectedOrder = order;
        setShown(orderDetailsplace, false);
        setShown(orderDetailsBox, true);
        orderNumber.setText("Order #" + order.getId());
        orderTotal.setText("Total: $" + order.getTotalAmount().toPlainString());
        readableLocation.setText(order.getDeliveryAddress());
        exactLoaction.setText(String.format("Location: %.6f, %.6f", order.getDeliveryLatitude(), order.getDeliveryLongitude()));
        OrderItemInfo.getChildren().clear();
        OrderItemInfo.getRowConstraints().clear();
        OrderItemInfo.addRow(0, cell("Item", true), cell("Qty", true), cell("Subtotal", true));
        int row = 1;
        for (OrderItem item : order.getItems()) {
            BigDecimal subtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            OrderItemInfo.addRow(row++, cell(item.getItemName() + " ($" + item.getUnitPrice().toPlainString() + ")", false),
                    cell("x" + item.getQuantity(), false), cell("$" + subtotal.toPlainString(), false));
        }
        // Wait for layout after revealing the previously hidden map.
        Platform.runLater(this::showMap);
    }
    private Label cell(String text, boolean heading) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-font-size: 14;" + (heading ? "-fx-font-weight: bold;" : ""));
        return label;
    }
    private void showMap() {
        if (mapReady && selectedOrder != null) {
            try {
                addressMapView.getEngine().executeScript("map.invalidateSize(); showLocation("
                        + selectedOrder.getDeliveryLatitude() + "," + selectedOrder.getDeliveryLongitude() + ")");
            } catch (RuntimeException e) {
                exactLoaction.setText("Map unavailable. Location: " + selectedOrder.getDeliveryLatitude()
                        + ", " + selectedOrder.getDeliveryLongitude());
            }
        }
    }
    private void clearDetails() {
        selectedOrder = null;
        setShown(orderDetailsBox, false);
        setShown(orderDetailsplace, true);
    }
    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
    private void setBusy(boolean value) {
        busy = value;
        refreshBtn.setDisable(value);
        orderContainer.setDisable(value);
    }
    private <T> void runAsync(Callable<T> work, Consumer<T> success, boolean reloadOnValidation) {
        setBusy(true);
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return work.call(); }
        };
        task.setOnSucceeded(event -> { setBusy(false); success.accept(task.getValue()); });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable error = task.getException();
            if (error instanceof OrderValidationException) {
                showError(error.getMessage());
                if (reloadOnValidation) refreshAction();
            } else {
                showError("Unable to access orders. Please try refreshing.");
            }
        });
        Thread thread = new Thread(task, "manager-orders");
        thread.setDaemon(true);
        thread.start();
    }
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Restaurant Orders");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
