package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;

import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.model.user.User;

import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.OrderService;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CustomerOrdersController {

    @FXML
    private TabPane ordersTabPane;

    @FXML
    private TilePane allOrdersContainer;

    @FXML
    private TilePane pendingOrdersContainer;

    @FXML
    private TilePane confirmedOrdersContainer;

    @FXML
    private TilePane pastOrdersContainer;

    @FXML
    private Label detailsHeaderLabel;

    @FXML
    private Label detailsAddressLabel;

    @FXML
    private Label detailsStatusLabel;

    @FXML
    private Label detailsTotalLabel;
    @FXML private Label detailsSubtotalLabel;
    @FXML private Label detailsDeliveryFeeLabel;
    @FXML private Label detailsDistanceLabel;
    @FXML private Label detailsAdjustmentsLabel;

    @FXML
    private VBox orderDetailsItemsContainer;

    private com.example.smartfooddeliverysystem.service.PaymentService paymentService;
    private com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot paymentData=com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot.unavailable();
    @FXML private PaymentSummaryController paymentSummaryController;
    public void setPaymentService(com.example.smartfooddeliverysystem.service.PaymentService service){paymentService=service;}
    private OrderService orderService;
    private RestaurantRepository restaurantRepository = new RestaurantRepositoryPostgres();
    private final Map<Long, String> restaurantNameCache = new HashMap<>();
    private List<Order> loadedOrders = List.of();
    private Long requestedOrderId;
    private boolean ordersLoaded;
    private long loadVersion;
    private boolean loading,cancelling,active=true;
    private Order selectedOrder;
    @FXML private Label scheduleDetailsLabel;
    @FXML private javafx.scene.control.Button timelineButton;
    private final javafx.animation.Timeline refreshTimer=new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(15),e->{
        if(allOrdersContainer.getScene()!=null && allOrdersContainer.getScene().getWindow()!=null && allOrdersContainer.getScene().getWindow().isShowing())loadCustomerOrders();
    }));
    @FXML private void refreshAction(){loadCustomerOrders();}
    @FXML private void timelineAction(){if(selectedOrder!=null)com.example.smartfooddeliverysystem.presentation.util.OrderDialogs.timeline(timelineButton,selectedOrder,orderService.getTime());}

    public void setRestaurantRepository(RestaurantRepository repository) { restaurantRepository = java.util.Objects.requireNonNull(repository); }


    public void selectOrder(Long orderId) {
        requestedOrderId = orderId;
        if (ordersLoaded) showRequestedOrder();
    }

    private void showRequestedOrder() {
        if (requestedOrderId == null) return;
        Long requested=requestedOrderId;requestedOrderId=null;
        ordersTabPane.getSelectionModel().select(0);
        loadedOrders.stream().filter(order -> requested.equals(order.getId())).findFirst()
                .ifPresentOrElse(this::displayOrderDetails,
                        () -> {
                            selectedOrder=null;paymentSummaryController.hide();timelineButton.setVisible(false);timelineButton.setManaged(false);scheduleDetailsLabel.setText("");
                            detailsHeaderLabel.setText("This order is no longer available for your account.");
                            detailsAddressLabel.setText(""); detailsStatusLabel.setText(""); detailsTotalLabel.setText("");
                            detailsSubtotalLabel.setText(""); detailsDeliveryFeeLabel.setText(""); detailsDistanceLabel.setText("");
                            detailsAdjustmentsLabel.setText("");
                            orderDetailsItemsContainer.getChildren().clear();
                        });
    }

    private record OrdersData(List<Order> orders, Map<Long, String> names,com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot payments) { }

    public void setOrderService(OrderService orderService) {
        this.orderService = orderService;
        loadCustomerOrders();
    }

    @FXML
    public void initialize() {
        refreshTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        allOrdersContainer.sceneProperty().addListener((o,old,scene)->{active=scene!=null;if(active)refreshTimer.playFromStart();else{refreshTimer.stop();loadVersion++;}});
        paymentSummaryController.setOnReceipt(payment->com.example.smartfooddeliverysystem.presentation.util.PaymentDialogs.receipt(timelineButton,payment,orderService.getTime(),null));
        timelineButton.setVisible(false);timelineButton.setManaged(false);
        setupTilePane(allOrdersContainer);
        setupTilePane(pendingOrdersContainer);
        setupTilePane(confirmedOrdersContainer);
        setupTilePane(pastOrdersContainer);
    }

    private void setupTilePane(TilePane tilePane) {
        if (tilePane != null) {
            tilePane.setHgap(15);
            tilePane.setVgap(15);
            tilePane.setPrefColumns(2);
        }
    }

    public void loadCustomerOrders() {
        if(loading || cancelling || !active)return;
        if (orderService == null) {
            System.err.println("[DEBUG] OrderService is NULL. Ensure setOrderService() is called.");
            return;
        }

        User customer;
        try {
            customer = UserSession.getCurrentUser();
        } catch (IllegalStateException e) {
            System.err.println("[DEBUG] Session Exception: " + e.getMessage());
            AlertHelper.showError("Session Error", "No user logged in. Please log in again.");
            return;
        }

        loading=true;
        long version = ++loadVersion;
        ordersLoaded = false;
        if(selectedOrder==null)detailsHeaderLabel.setText("Loading orders…");
        UiTasks.run(() -> {
            List<Order> sorted = orderService.getCustomerOrders(customer.getId()).stream()
                    .filter(order -> customer.getId().equals(order.getCustomerId()))
                    .sorted(Comparator.comparing(Order::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
            Map<Long, String> names = new HashMap<>();
            for (Order order : sorted) names.computeIfAbsent(order.getRestaurantId(), id -> restaurantRepository.findById(id)
                    .map(Restaurant::getName).orElse("Restaurant #" + id));
            var payments=paymentService==null?com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot.unavailable()
                :com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.load(()->paymentService.getCustomerPayments(customer));
            return new OrdersData(sorted, names,payments);
        }, data -> {
            loading=false;
            if (!active || version != loadVersion || !sameSession(customer)) return;
            restaurantNameCache.clear(); restaurantNameCache.putAll(data.names());
            loadedOrders = data.orders();paymentData=data.payments();
            ordersLoaded = true;
            renderOrders(loadedOrders);
            if(selectedOrder!=null){Long selectedId=selectedOrder.getId();loadedOrders.stream().filter(order->selectedId.equals(order.getId())).findFirst().ifPresentOrElse(this::displayOrderDetails,()->{selectedOrder=null;paymentSummaryController.hide();timelineButton.setVisible(false);timelineButton.setManaged(false);scheduleDetailsLabel.setText("");detailsHeaderLabel.setText("Select an order to see details");});}
            else detailsHeaderLabel.setText("Select an order to see details");
            showRequestedOrder();
        }, error -> {
            loading=false;
            if (active && version == loadVersion && sameSession(customer)) detailsHeaderLabel.setText("Could not load orders. Use Refresh orders to retry.");
        });
    }

    private boolean sameSession(User customer) {
        try { return UserSession.getCurrentUser() == customer; }
        catch (IllegalStateException e) { return false; }
    }

    private void renderOrders(List<Order> sortedOrders) {

        allOrdersContainer.getChildren().clear();
        pendingOrdersContainer.getChildren().clear();
        confirmedOrdersContainer.getChildren().clear();
        pastOrdersContainer.getChildren().clear();
        if (sortedOrders.isEmpty()) { displayEmptyState(); return; }

        for (Order order : sortedOrders) {
            String restaurantName = getRestaurantName(order.getRestaurantId());

            Parent cardAll = createOrderCardNode(order, restaurantName);
            if (cardAll != null) {
                allOrdersContainer.getChildren().add(cardAll);
            }

            if (order.getStatus() == OrderStatus.PENDING) {
                Parent cardPending = createOrderCardNode(order, restaurantName);
                if (cardPending != null) pendingOrdersContainer.getChildren().add(cardPending);
            } else if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
                Parent cardPast = createOrderCardNode(order, restaurantName);
                if (cardPast != null) pastOrdersContainer.getChildren().add(cardPast);
            } else {
                Parent cardActive = createOrderCardNode(order, restaurantName);
                if (cardActive != null) confirmedOrdersContainer.getChildren().add(cardActive);
            }
        }
    }

    private void displayEmptyState() {
        allOrdersContainer.getChildren().clear();
        Label emptyLabel = new Label("No orders found for your account.");
        emptyLabel.setFont(Font.font(16));
        allOrdersContainer.getChildren().add(emptyLabel);
    }

    private Parent createOrderCardNode(Order order, String restaurantName) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerOrdersCard.fxml"));
            Parent cardNode = loader.load();

            CustomerOrdersCardController cardController = loader.getController();
            cardController.setTime(orderService.getTime());
            cardController.setOrderData(
                    order,
                    restaurantName,
                    this::displayOrderDetails,
                    this::handleCancelOrder
            );

            cardController.setPayment(paymentData.values().get(order.getId()),paymentData.available());
            return cardNode;
        } catch (IOException e) {
            System.err.println("[ERROR] Failed to load CustomerMyOrdersCard.fxml:");
            e.printStackTrace();
            return null;
        }
    }

    private void displayOrderDetails(Order order) {
        selectedOrder=order;timelineButton.setVisible(true);timelineButton.setManaged(true);
        paymentSummaryController.display(order,paymentData.values().get(order.getId()),paymentData.available(),orderService.getTime());
        var display=new com.example.smartfooddeliverysystem.presentation.util.TimeDisplay(orderService.getTime());
        scheduleDetailsLabel.setText(order.getScheduledFor()==null?"Delivery option: "+order.getType():"Requested: "+display.orderDate(order.getScheduledFor())+"\nConfirmation opens: "+display.orderDate(order.getConfirmationOpenAt())+"\nPreparation opens: "+display.orderDate(order.getPreparationReleaseAt()));
        detailsHeaderLabel.setText("Order #" + order.getId() + " - " + getRestaurantName(order.getRestaurantId()));
        detailsAddressLabel.setText("Address: " + (order.getDeliveryAddress() != null ? order.getDeliveryAddress() : "N/A"));
        detailsStatusLabel.setText("Status: " + order.getStatus().name());
        detailsTotalLabel.setText(String.format("Total: $%.2f", order.getTotalAmount()));
        detailsSubtotalLabel.setText("Food subtotal: $" + order.getFoodSubtotal().toPlainString());
        detailsDeliveryFeeLabel.setText("Delivery fee: $" + order.getDeliveryFee().toPlainString());
        detailsAdjustmentsLabel.setText(com.example.smartfooddeliverysystem.presentation.util.PricingDisplay.adjustments(order.getPricing()));
        detailsDistanceLabel.setText(order.getDeliveryDistanceKm() == null ? "Delivery distance: not recorded"
                : String.format("Delivery distance: %.2f km (straight-line)", order.getDeliveryDistanceKm()));

        if (orderDetailsItemsContainer != null) {
            orderDetailsItemsContainer.getChildren().clear();

            if (order.getItems() != null && !order.getItems().isEmpty()) {
                for (OrderItem item : order.getItems()) {
                    HBox itemRow = createOrderItemRow(item);
                    orderDetailsItemsContainer.getChildren().add(itemRow);
                }
            } else {
                Label noItemsLabel = new Label("No items registered under this order.");
                noItemsLabel.setFont(Font.font(14));
                orderDetailsItemsContainer.getChildren().add(noItemsLabel);
            }
        }
    }

    private HBox createOrderItemRow(OrderItem item) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        row.setSpacing(10);
        row.setStyle("-fx-padding: 8px; -fx-border-color: #E0E0E0; -fx-border-width: 0 0 1 0;");

        Label nameLabel = new Label(item.getItemName() + "  " + item.getQuantity() + "x");
        nameLabel.setFont(Font.font("System", 14));
        HBox.setHgrow(nameLabel, Priority.ALWAYS);

        Label priceLabel = new Label(String.format("$%.2f", item.getSubtotal()));
        priceLabel.setFont(Font.font("System", 14));

        row.getChildren().addAll(nameLabel, priceLabel);
        return row;
    }

    private void handleCancelOrder(Order order) {
        if(cancelling)return;
        User customer=UserSession.getCurrentUser();cancelling=true;loadVersion++;
        UiTasks.run(()->{orderService.cancelOrder(order.getId(),customer.getId());return null;},ignored->{
            cancelling=false;if(!active || !sameSession(customer))return;loadCustomerOrders();
        },error->{cancelling=false;if(!active || !sameSession(customer))return;AlertHelper.showError("Cancel order",error instanceof IllegalArgumentException || error instanceof IllegalStateException?error.getMessage():"Unable to cancel. Refresh and retry.");loadCustomerOrders();});
    }

    private String getRestaurantName(Long restaurantId) {
        if (restaurantId == null) return "Unknown";
        return restaurantNameCache.getOrDefault(restaurantId, "Restaurant #" + restaurantId);
    }
}
