package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;

import com.example.smartfooddeliverysystem.service.OrderService;
import javafx.application.Platform;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.presentation.util.PaymentDisplay;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.VBox;
import java.time.Instant;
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
    @FXML private Label summaryCashLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label distanceLabel;
    @FXML private Label deliveryFeeLabel;
    @FXML private Label pricingStatusLabel;
    @FXML private Button refreshPriceBtn;
    @FXML private Button backBtn;
    @FXML private ChoiceBox<OrderType> deliveryTypeChoice;
    @FXML private VBox schedulePanel;
    @FXML private Label scheduleLabel,scheduleWindowLabel;
    @FXML private Button changeScheduleButton;
    private Instant scheduledFor;
    private FulfillmentSettings schedulingSettings;
    @FXML private TextField promoCodeField;
    @FXML private Button applyPromoButton,removePromoButton;
    @FXML private Label discountLabel,freeDeliveryLabel,peakSurchargeLabel,expressSurchargeLabel,offerLabel,promoStatusLabel;
    @FXML private Label checkoutPaymentLabel;
    private java.util.function.Consumer<com.example.smartfooddeliverysystem.model.order.Order> onOrderPlaced;
    public void setOnOrderPlaced(java.util.function.Consumer<com.example.smartfooddeliverysystem.model.order.Order> action){onOrderPlaced=action;}
    private String appliedCode;
    private boolean suppressTypeChange;
    private final Cart cart = UserSession.getInstance().getCart();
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
        deliveryTypeChoice.getItems().setAll(OrderType.values());
        deliveryTypeChoice.setConverter(new javafx.util.StringConverter<>() {
            public String toString(OrderType v){return v==null?"":v==OrderType.EXPRESS?"Express — priority driver assignment":v==OrderType.SCHEDULED?"Scheduled — choose a future delivery time":"Standard delivery";}
            public OrderType fromString(String v){return OrderType.valueOf(v);}
        });
        deliveryTypeChoice.setValue(OrderType.STANDARD);
        deliveryTypeChoice.valueProperty().addListener((o,a,b)->{if(!suppressTypeChange){showSchedule();refreshPriceAction();}});
        showSchedule();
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
        subtotalLabel.setText("$" + cart.getTotalAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        updateProcessButton();
        UiTasks.run(service::getSchedulingSettings,s->{if(!active)return;schedulingSettings=s;showSchedule();},e->{if(active)scheduleWindowLabel.setText("Could not load scheduling settings. Click Choose time to retry.");});
        UiTasks.run(service::getPricingSettings,s->{
            if(!active || placing || quote!=null || s==null)return;
            if(updateDeliveryOptions(s.expressEnabled()))refreshPriceAction();
            showOffer(s.freeDeliveryEnabled()?s.freeDeliveryThreshold():null,cart.getTotalAmount());
        },e->{if(active)offerLabel.setText("Offers will be checked when you select a delivery location.");});
    }

    private boolean updateDeliveryOptions(boolean expressEnabled) {
        var selected=deliveryTypeChoice.getValue();
        suppressTypeChange=true;
        try {
            deliveryTypeChoice.getItems().setAll(expressEnabled?java.util.List.of(OrderType.values()):java.util.List.of(OrderType.STANDARD,OrderType.SCHEDULED));
            deliveryTypeChoice.setValue(!expressEnabled && selected==OrderType.EXPRESS?OrderType.STANDARD:selected);
        } finally { suppressTypeChange=false; }
        return selected!=deliveryTypeChoice.getValue();
    }

    private void updateProcessButton() {
        processBtn.setDisable(!active || placing || quote == null || deliveryAddress.getText().isBlank()
                || quote.deliveryType()!=billingType() || (deliveryTypeChoice.getValue()==OrderType.SCHEDULED && scheduledFor==null));
        refreshPriceBtn.setDisable(!active || placing || latitude == null || longitude == null);
        applyPromoButton.setDisable(!active || placing || latitude==null || longitude==null);
        removePromoButton.setDisable(!active || placing || appliedCode==null);
        removePromoButton.setVisible(appliedCode!=null);removePromoButton.setManaged(appliedCode!=null);
        String action=deliveryTypeChoice.getValue()==OrderType.SCHEDULED?"Place scheduled order":"Place order";
        processBtn.setText(quote==null?action:action+" · $"+quote.totalAmount().toPlainString());
    }

    private com.example.smartfooddeliverysystem.model.order.Order.OrderType billingType(){
        return deliveryTypeChoice.getValue()==OrderType.EXPRESS?com.example.smartfooddeliverysystem.model.order.Order.OrderType.EXPRESS:com.example.smartfooddeliverysystem.model.order.Order.OrderType.STANDARD;
    }
    private void showSchedule(){
        boolean scheduled=deliveryTypeChoice.getValue()==OrderType.SCHEDULED;
        schedulePanel.setVisible(scheduled);schedulePanel.setManaged(scheduled);
        processBtn.setText(scheduled?"Place scheduled order":"Place order");
        if(scheduledFor!=null && orderService!=null && schedulingSettings!=null){
            TimeDisplay display=new TimeDisplay(orderService.getTime());
            scheduleLabel.setText(display.orderDate(scheduledFor)+" · "+orderService.getTime().zone());
            scheduleWindowLabel.setText("Confirm from "+display.orderDate(scheduledFor.minusSeconds(schedulingSettings.confirmationLeadMinutes()*60L))+"; prepare from "+display.orderDate(scheduledFor.minusSeconds(schedulingSettings.preparationLeadMinutes()*60L))+".");
        }
        updateProcessButton();
    }
    @FXML private void scheduleAction(){
        if(placing || !active || orderService==null)return;
        changeScheduleButton.setDisable(true);
        UiTasks.run(orderService::getSchedulingSettings,settings->{
            changeScheduleButton.setDisable(false);if(!active)return;schedulingSettings=settings;
            try {
                FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/ScheduleDeliveryDialog.fxml"));Parent form=loader.load();
                loader.<ScheduleDeliveryController>getController().initializeData(orderService,settings,scheduledFor,selected->{scheduledFor=selected;showSchedule();refreshPriceAction();});
                ModalDialogs.createAdaptive(changeScheduleButton,form,"Scheduled delivery",()->false).showAndWait();
            }catch(java.io.IOException e){scheduleWindowLabel.setText("Unable to open the scheduling form. Please retry.");}
        },e->{changeScheduleButton.setDisable(false);if(active)scheduleWindowLabel.setText("Unable to load scheduling settings. Check migrations 007 and 008 and retry.");});
    }
    private void showOffer(java.math.BigDecimal threshold,java.math.BigDecimal subtotal){
        if(threshold==null){offerLabel.setText("No automatic free-delivery offer is currently active.");return;}
        java.math.BigDecimal remaining=threshold.subtract(subtotal);
        offerLabel.setText("Free standard delivery on food orders of $"+threshold.toPlainString()+" or more. "
            +(remaining.signum()>0?"Add $"+remaining.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" more to qualify.":"Your order qualifies!")
            +" Peak and Express surcharges still apply.");
    }
    @FXML private void applyPromoAction(){
        if(placing || !active)return;
        if(promoCodeField.getText().isBlank()){promoStatusLabel.setText("Enter a promo code first.");return;}
        appliedCode=com.example.smartfooddeliverysystem.model.promotion.Promotion.normalize(promoCodeField.getText());refreshPriceAction();
    }
    @FXML private void removePromoAction(){if(placing || !active)return;appliedCode=null;promoCodeField.clear();promoStatusLabel.setText("Promo code removed.");refreshPriceAction();}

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
        if (!active || placing) return;
        long revision = ++quoteRevision;
        quote = null;setPaymentAmount(null);
        summaryCashLabel.setText("Your cash amount appears after the delivery price is calculated.");
        totalLabel.setText("—");
        deliveryFeeLabel.setText("—");discountLabel.setText("—");freeDeliveryLabel.setText("—");peakSurchargeLabel.setText("—");expressSurchargeLabel.setText("—");
        updateProcessButton();
        if (latitude == null || longitude == null || orderService == null) return;
        if(deliveryTypeChoice.getValue()==OrderType.SCHEDULED && scheduledFor==null){pricingStatusLabel.setText("Choose a scheduled delivery time to calculate your total.");return;}
        deliveryFeeLabel.setText("Calculating...");
        distanceLabel.setText("Delivery distance: calculating...");
        totalLabel.setText("Calculating...");
        pricingStatusLabel.setText("Checking current menu prices and delivery location...");
        updateProcessButton();
        double lat = latitude, lng = longitude;
        var requests = OrderService.orderItems(cart);
        var type=deliveryTypeChoice.getValue();String code=appliedCode;
        String address=deliveryAddress.getText();Instant target=type==OrderType.SCHEDULED?scheduledFor:null;
        UiTasks.run(() -> orderService.quoteOrder(new OrderPlacementRequest(restaurant.getId(),address,lat,lng,requests,type,target,code,null)), result -> {
            if (!active || revision != quoteRevision) return;
            if(updateDeliveryOptions(result.expressAvailable())){refreshPriceAction();return;}
            quote = result;setPaymentAmount(result.totalAmount());
            summaryCashLabel.setText("Pay $"+result.totalAmount().toPlainString()+" in cash when your order arrives.");
            subtotalLabel.setText("$" + result.foodSubtotal().toPlainString());
            deliveryFeeLabel.setText("$" + result.deliveryFee().toPlainString());
            discountLabel.setText("−$"+result.foodDiscount().toPlainString());
            freeDeliveryLabel.setText("−$"+result.freeDeliverySaving().toPlainString());
            peakSurchargeLabel.setText("+$"+result.peakSurcharge().toPlainString());
            expressSurchargeLabel.setText("+$"+result.expressSurcharge().toPlainString());
            promoStatusLabel.setText(result.promoCode()==null?"Enter a restaurant code to get a food discount.":"Applied "+result.promoCode()+" — saved $"+result.foodDiscount().toPlainString());
            showOffer(result.freeDeliveryThreshold(),result.foodSubtotal());
            distanceLabel.setText(String.format("Delivery distance: %.2f km (straight-line)", result.distanceKm()));
            totalLabel.setText("$" + result.totalAmount().toPlainString());
            pricingStatusLabel.setText("Prices are checked again when you place the order.");
            updateProcessButton();
        }, error -> {
            if (!active || revision != quoteRevision) return;
            deliveryFeeLabel.setText("Unavailable");
            distanceLabel.setText("Delivery distance: unavailable");
            totalLabel.setText("Unavailable");
            pricingStatusLabel.setText(error instanceof IllegalArgumentException ? error.getMessage()
                    : "Could not calculate the price. Click Update price to retry.");
            promoStatusLabel.setText(code==null?"":error instanceof IllegalArgumentException?error.getMessage():"Unable to check this code. Retry or remove it.");
            discountLabel.setText("Unavailable");freeDeliveryLabel.setText("Unavailable");peakSurchargeLabel.setText("Unavailable");expressSurchargeLabel.setText("Unavailable");
            updateProcessButton();
            if(type==OrderType.EXPRESS && error instanceof IllegalArgumentException) {
                UiTasks.run(orderService::getPricingSettings,settings->{
                    if(!active || placing || revision!=quoteRevision || quote!=null || settings==null)return;
                    if(updateDeliveryOptions(settings.expressEnabled()))refreshPriceAction();
                },ignored->{});
            }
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
            user = UserSession.getInstance().getCurrentUser();
            if (user == null || !user.isActive() || user.getRole() != Role.CUSTOMER) {
                throw new IllegalArgumentException("Please log in as a customer to place an order.");
            }
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.WARNING, "Order Validation", "Please log in as a customer to place an order.");
            return;
        }
        String address = deliveryAddress.getText().trim();
        double lat = latitude, lng = longitude;
        var requests = OrderService.orderItems(cart);
        var type=deliveryTypeChoice.getValue();String code=appliedCode;OrderPriceBreakdown confirmed=quote;
        setPlacing(true);
        Instant target=type==OrderType.SCHEDULED?scheduledFor:null;
        UiTasks.run(() -> orderService.placeOrder(user.getId(),new OrderPlacementRequest(restaurant.getId(),address,lat,lng,requests,type,target,code,confirmed)), order -> {
            if (!sameSession(user)) {setPlacing(false);return;}
            active=false;quoteRevision++;updateProcessButton();cart.clear();
            showPlacedOrder(order);setPlacing(false);
            if(!sameSession(user))return;
            if(onOrderPlaced!=null)onOrderPlaced.accept(order);else onSuccess.run();
        }, error -> {
            setPlacing(false);
            if (!active || !sameSession(user)) return;
            if (error instanceof IllegalArgumentException) showAlert(Alert.AlertType.WARNING, "Order Validation", error.getMessage());
            else showAlert(Alert.AlertType.ERROR, "Order Failed", "Unable to place the order. Your cart has been kept. Please try again.");
            refreshPriceAction();
        });
    }

    private void setPlacing(boolean value) {
        placing = value;
        deliveryAddress.setDisable(value); deliveryMap.setDisable(value); backBtn.setDisable(value);
        deliveryTypeChoice.setDisable(value);promoCodeField.setDisable(value);changeScheduleButton.setDisable(value);
        updateProcessButton();
    }

    private boolean sameSession(User user) {
        try { return UserSession.getInstance().getCurrentUser() == user; }
        catch (IllegalStateException e) { return false; }
    }

    protected void showPlacedOrder(com.example.smartfooddeliverysystem.model.order.Order order){
        com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.orderPlaced(processBtn,order,orderService.getTime());
    }
    protected void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void setPaymentAmount(java.math.BigDecimal amount){
        checkoutPaymentLabel.setText(amount==null?"Nothing is collected now. The final cash amount appears after your delivery price is calculated."
            :"Nothing is collected now. Pay "+PaymentDisplay.money(amount)+" to the driver when your order arrives.");
    }
}
