package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import javafx.util.StringConverter;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.application.Platform;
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
    @FXML private Label coordinatesLabel;
    @FXML private Label emptyOrdersLabel;
    @FXML private VBox orderContainer;
    @FXML private VBox orderDetailsBox;
    @FXML private Label detailsPlaceholderLabel;
    @FXML private Label orderTotal;
    @FXML private Label foodSubtotalLabel;
    @FXML private Label deliveryFeeLabel;
    @FXML private Label pricingAdjustmentsLabel;
    @FXML private Label deliveryDistanceLabel;
    @FXML private Label orderNumber;
    @FXML private Label readableLocation;
    @FXML private GridPane orderItemsGrid;
    @FXML private Button refreshButton;
    @FXML private ChoiceBox<OrderStatus> ordersType;
    @FXML private Label ordersTypeLabel;
    @FXML private Label assignedDriverLabel;
    private com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery;
    private long detailsRevision;
    private OrderService orderService;
    private User manager;
    private Order selectedOrder;
    private Long selectedAfterPayment;
    private boolean mapReady;
    private boolean busy,active=true,paymentDialogOpen;
    private com.example.smartfooddeliverysystem.service.ApplicationTime time=com.example.smartfooddeliverysystem.service.ApplicationTime.system();
    private com.example.smartfooddeliverysystem.service.PaymentService paymentService;
    private com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot paymentData=com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot.unavailable();
    @FXML private PaymentSummaryController paymentSummaryController;
    @FXML private Button collectCashButton;
    public void setPaymentService(com.example.smartfooddeliverysystem.service.PaymentService service){paymentService=service;}
    private record OrdersData(List<Order> orders,com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot payments,String warning){}
    @FXML private void collectCashAction(){if(selectedOrder!=null)openCashCollection(selectedOrder);}
    private void openCashCollection(Order order){
        if(busy || paymentDialogOpen || paymentService==null || order.getStatus()!=OrderStatus.OUT_FOR_DELIVERY)return;
        paymentDialogOpen=true;
        try{
            var result=com.example.smartfooddeliverysystem.presentation.util.PaymentDialogs.collect(orderContainer,order,manager,paymentService,delivery);
            paymentDialogOpen=false;
            if(!active)return;
            if(result.isPresent()){
                selectedAfterPayment=order.getId();
                if(ordersType.getValue()!=OrderStatus.DELIVERED)ordersType.setValue(OrderStatus.DELIVERED);else refreshAction();
                com.example.smartfooddeliverysystem.presentation.util.PaymentDialogs.receipt(orderContainer,result.get().value(),time,result.get().warning());
            }else refreshAction();
        }catch(java.io.UncheckedIOException error){showError("Unable to open cash collection. Refresh and retry.");}
        finally{paymentDialogOpen=false;}
    }
    @FXML private CheckBox upcomingOnly;
    @FXML private Label scheduleDetailsLabel;
    @FXML private Button timelineButton;
    private final javafx.animation.Timeline refreshTimer=new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(15),e->loadOrders(true)));
    private long loadRevision;
    @FXML private void upcomingAction(){clearDetails();refreshAction();}
    @FXML private void timelineAction(){if(selectedOrder!=null)com.example.smartfooddeliverysystem.presentation.util.OrderDialogs.timeline(orderContainer,selectedOrder,orderService.getTime());}

    @FXML public void initialize() {
        refreshTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        orderContainer.sceneProperty().addListener((o,old,scene)->{
            active=scene!=null;
            if(scene==null){refreshTimer.stop();loadRevision++;detailsRevision++;}else refreshTimer.playFromStart();
        });
        ordersType.getItems().setAll(OrderStatus.values());
        ordersType.setConverter(new StringConverter<>() {
            @Override public String toString(OrderStatus status) { return status == null ? "" : status.getDisplayName(); }
            @Override public OrderStatus fromString(String text) { throw new UnsupportedOperationException(); }
        });
        ordersType.setValue(OrderStatus.PENDING);
        ordersTypeLabel.setText("Pending Orders");
        ordersType.valueProperty().addListener((obs, previous, status) -> {
            if (status == null) return;
            ordersTypeLabel.setText(status.getDisplayName() + " Orders");
            clearDetails();
            orderContainer.getChildren().clear();
            setShown(emptyOrdersLabel, false);
            refreshAction();
        });
        paymentSummaryController.setOnReceipt(payment->com.example.smartfooddeliverysystem.presentation.util.PaymentDialogs.receipt(orderContainer,payment,time,null));
        clearDetails();
        setShown(emptyOrdersLabel, false);
        addressMapView.getEngine().getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            mapReady = state == Worker.State.SUCCEEDED;
            if (mapReady) showMap();
        });
        addressMapView.getEngine().load(getClass().getResource(
                "/com/example/smartfooddeliverysystem/map/map-viewer.html").toExternalForm());
    }
    public void initializeData(OrderService service, User manager, com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery) {
        this.orderService = service;this.time=service.getTime();
        this.manager = manager;
        this.delivery = delivery;
        refreshAction();
    }
    @FXML private void refreshAction(){loadOrders(false);}
    private void loadOrders(boolean automatic) {
        if (busy || paymentDialogOpen || orderService == null || !active) return;
        if(automatic && (orderContainer.getScene()==null || orderContainer.getScene().getWindow()==null || !orderContainer.getScene().getWindow().isShowing()))return;
        OrderStatus status=ordersType.getValue();boolean upcoming=upcomingOnly.isSelected();long revision=++loadRevision;
        setBusy(true);
        com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(()->{
            String warning=automatic?null:delivery.retryDispatch(manager);
            List<Order> orders=upcoming?orderService.getUpcomingManagerOrders(manager):orderService.getManagerOrders(manager,status);
            var payments=paymentService==null?com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.Snapshot.unavailable()
                :com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay.load(()->paymentService.getManagerPayments(manager));
            return new OrdersData(orders,payments,warning);
        },result->{
            setBusy(false);if(!active || revision!=loadRevision)return;
            if(result.warning()!=null)showError(result.warning());paymentData=result.payments();renderOrders(result.orders());
        },error->{setBusy(false);if(!active || revision!=loadRevision)return;
            emptyOrdersLabel.setText("Unable to refresh orders. Use Refresh to retry.");setShown(emptyOrdersLabel,true);
            if(!automatic)showError("Unable to access orders. Please try refreshing.");
        });
    }
    private void renderOrders(List<Order> orders) {
        try {
            java.util.ArrayList<Parent> cards = new java.util.ArrayList<>();
            for (Order order : orders) {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ManagerOrderCard.fxml"));
                Parent card = loader.load();
                ManagerOrderCardController controller = loader.getController();
                controller.setTime(time);
                controller.setData(order, this::advanceOrder, this::showDetails);
                controller.setPayment(paymentData.values().get(order.getId()),paymentData.available());
                cards.add(card);
            }
            orderContainer.getChildren().setAll(cards);
            if(selectedAfterPayment!=null){
                Long id=selectedAfterPayment;selectedAfterPayment=null;
                orders.stream().filter(order->id.equals(order.getId())).findFirst().ifPresent(this::showDetails);
            }
            emptyOrdersLabel.setText(upcomingOnly.isSelected()?"No upcoming scheduled orders.":"No " + ordersType.getValue().getDisplayName().toLowerCase(java.util.Locale.ROOT) + " orders at the moment");
            setShown(emptyOrdersLabel, orders.isEmpty());
            if (selectedOrder != null) {
                Long selectedId = selectedOrder.getId();
                orders.stream().filter(order -> order.getId().equals(selectedId)).findFirst()
                        .ifPresentOrElse(this::showDetails, this::clearDetails);
            }
        } catch (IOException e) {
            showError("Unable to display orders. Please refresh.");
        }
    }
    private void advanceOrder(Order order) {
        if (busy) return;
        if(order.getStatus()==OrderStatus.OUT_FOR_DELIVERY){openCashCollection(order);return;}
        if(order.getStatus()==OrderStatus.PENDING && order.getScheduledFor()!=null){
            com.example.smartfooddeliverysystem.presentation.util.OrderDialogs.confirm(orderContainer,"Confirm scheduled order?",
                "Accept order #"+order.getId()+"? Preparation remains locked until "+new com.example.smartfooddeliverysystem.presentation.util.TimeDisplay(orderService.getTime()).orderDate(order.getPreparationReleaseAt())+".",
                "Confirm order",()->performAdvance(order));return;
        }
        performAdvance(order);
    }
    private void performAdvance(Order order){
        runAsync(() -> delivery.advanceOrder(manager,order.getId(),order.getStatus()),
                result -> {
                    if(result.warning()!=null) showError(result.warning());
                    if (selectedOrder != null && selectedOrder.getId().equals(order.getId())) clearDetails();
                    refreshAction();
                }, true);
    }
    private void showDetails(Order order) {
        selectedOrder = order;
        var payment=paymentData.values().get(order.getId());
        paymentSummaryController.display(order,payment,paymentData.available(),time);
        boolean canCollect=order.getStatus()==OrderStatus.OUT_FOR_DELIVERY;
        collectCashButton.setVisible(canCollect);collectCashButton.setManaged(canCollect);
        collectCashButton.setDisable(busy || !paymentData.available() || payment==null || payment.status()!=com.example.smartfooddeliverysystem.model.payment.PaymentStatus.UNPAID || !order.canRecordDelivery());
        scheduleDetailsLabel.setText(order.getScheduledFor()==null?"Delivery option: "+order.getType():"Requested: "+format(order.getScheduledFor())+"\nConfirm from: "+format(order.getConfirmationOpenAt())+"\nPrepare from: "+format(order.getPreparationReleaseAt()));
        timelineButton.setVisible(true);timelineButton.setManaged(true);
        long revision=++detailsRevision;
        assignedDriverLabel.setText(order.getDriverId()==null?(order.getStatus()==OrderStatus.READY?"Waiting for driver assignment":"No assigned driver"):"Loading assigned driver...");
        if(order.getDriverId()!=null) {
            com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(
                    ()->delivery.getAssignedDriver(manager,order.getId()), driver->{
                        if(revision!=detailsRevision) return;
                        assignedDriverLabel.setText(driver.map(d->"Driver: "+d.getFullName()+" | "+d.getPhoneNumber()
                                +" | "+d.getVehicleType().getDisplayName()).orElse("Assigned driver unavailable"));
                    }, error->{ if(revision==detailsRevision) assignedDriverLabel.setText("Unable to load driver details. Refresh to retry."); });
        }
        setShown(detailsPlaceholderLabel, false);
        setShown(orderDetailsBox, true);
        orderNumber.setText("Order #" + order.getId());
        orderTotal.setText("Total: $" + order.getTotalAmount().toPlainString());
        foodSubtotalLabel.setText("Food subtotal: $" + order.getFoodSubtotal().toPlainString());
        deliveryFeeLabel.setText("Delivery fee: $" + order.getDeliveryFee().toPlainString());
        pricingAdjustmentsLabel.setText(com.example.smartfooddeliverysystem.presentation.util.PricingDisplay.adjustments(order.getPricing()));
        deliveryDistanceLabel.setText(order.getDeliveryDistanceKm() == null ? "Delivery distance: not recorded"
                : String.format("Delivery distance: %.2f km (straight-line)", order.getDeliveryDistanceKm()));
        readableLocation.setText(order.getDeliveryAddress());
        coordinatesLabel.setText(String.format("Location: %.6f, %.6f", order.getDeliveryLatitude(), order.getDeliveryLongitude()));
        orderItemsGrid.getChildren().clear();
        orderItemsGrid.getRowConstraints().clear();
        orderItemsGrid.addRow(0, cell("Item", true), cell("Qty", true), cell("Subtotal", true));
        int row = 1;
        for (OrderItem item : order.getItems()) {
            BigDecimal subtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            orderItemsGrid.addRow(row++, cell(item.getItemName() + " ($" + item.getUnitPrice().toPlainString() + ")", false),
                    cell("x" + item.getQuantity(), false), cell("$" + subtotal.toPlainString(), false));
        }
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
                coordinatesLabel.setText("Map unavailable. Location: " + selectedOrder.getDeliveryLatitude()
                        + ", " + selectedOrder.getDeliveryLongitude());
            }
        }
    }
    private String format(java.time.Instant instant){return new com.example.smartfooddeliverysystem.presentation.util.TimeDisplay(orderService.getTime()).orderDate(instant);}
    private void clearDetails() {
        detailsRevision++;
        selectedOrder = null;paymentSummaryController.hide();collectCashButton.setVisible(false);collectCashButton.setManaged(false);
        setShown(orderDetailsBox, false);
        setShown(detailsPlaceholderLabel, true);
    }
    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
    private void setBusy(boolean value) {
        busy = value;
        refreshButton.setDisable(value);
        if(value)collectCashButton.setDisable(true);
        ordersType.setDisable(value || upcomingOnly.isSelected());upcomingOnly.setDisable(value);
        ordersTypeLabel.setText(upcomingOnly.isSelected()?"Upcoming scheduled orders":ordersType.getValue().getDisplayName()+" Orders");
        orderContainer.setDisable(value);
    }
    private <T> void runAsync(Callable<T> work, Consumer<T> success, boolean reloadOnValidation) {
        setBusy(true);
        com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(work,
                value->{setBusy(false); success.accept(value);}, error->{
                    setBusy(false);
                    if(error instanceof OrderValidationException) {
                        showError(error.getMessage());
                        if(reloadOnValidation) refreshAction();
                    } else showError("Unable to access orders. Please try refreshing.");
                });
    }
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Restaurant Orders");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
