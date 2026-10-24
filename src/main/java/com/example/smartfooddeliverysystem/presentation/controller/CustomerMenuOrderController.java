package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.CartService;
import com.example.smartfooddeliverysystem.service.MenuService;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.function.Consumer;
import static com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay.shown;

public class CustomerMenuOrderController {
    @FXML private MenuController menuViewController;
    @FXML private BorderPane menuOrderPage;
    @FXML private Parent menuView;
    @FXML private ImageView restaurantImage;
    @FXML private Node restaurantPlaceholder;
    @FXML private Label restaurantNameLabel,restaurantLocation,minimumLabel,totalAmountLabel,basketCount,basketRestaurant,freeDeliveryOfferLabel,minimumHint,statusLabel;
    @FXML private VBox orderItemsVBox,emptyBasket;
    @FXML private Button orderButton,cancelButton,backButton;
    private final CartService cart=CartService.getInstance();
    private OrderService orderService;
    private Restaurant restaurant;
    private PricingSettings pricingSettings;
    private Consumer<Restaurant> onCheckout;
    private Runnable onBack=()->{};
    private User user;
    private boolean disposed,checkoutBusy,menuAvailable;
    private long pricingRevision,checkoutRevision;
    @FXML public void initialize(){
        user=CustomerBrowseDisplay.user();
        menuOrderPage.sceneProperty().addListener((o,old,scene)->{if(old!=null&&scene==null){disposed=true;pricingRevision++;checkoutRevision++;}});
        refreshOrderSummary();
    }
    public void setOnBack(Runnable onBack){this.onBack=Objects.requireNonNull(onBack);}
    public void setOnCheckout(Consumer<Restaurant> onCheckout){this.onCheckout=onCheckout;}
    public void setMenuService(MenuService service){menuViewController.setMenuService(service);}
    public void initializeData(Restaurant restaurant){
        this.restaurant=Objects.requireNonNull(restaurant);
        restaurantNameLabel.setText(restaurant.getName());restaurantLocation.setText(CustomerBrowseDisplay.address(restaurant));
        minimumLabel.setText("Minimum order "+CustomerBrowseDisplay.money(minimum()));
        MenuDisplay.image(restaurantImage,restaurantPlaceholder,restaurant.getIconUrl());
        menuViewController.setOnAvailabilityChanged(available->{menuAvailable=available;refreshOrderSummary();});
        menuViewController.loadMenuForRestaurant(restaurant,(item,quantity)->{shown(statusLabel,false);refreshOrderSummary();});
        refreshOrderSummary();
    }
    public void setOrderService(OrderService service){
        orderService=Objects.requireNonNull(service);long version=++pricingRevision;
        UiTasks.run(service::getPricingSettings,settings->{if(disposed||version!=pricingRevision||!CustomerBrowseDisplay.sameSession(user))return;pricingSettings=settings;updateOffer();},error->{if(disposed||version!=pricingRevision||!CustomerBrowseDisplay.sameSession(user))return;pricingSettings=null;updateOffer();});
    }
    private BigDecimal minimum(){return restaurant==null||restaurant.getMinimumOrderValue()==null?BigDecimal.ZERO:restaurant.getMinimumOrderValue();}
    public void refreshOrderSummary(){
        orderItemsVBox.getChildren().clear();
        try{
            for(Cart.CartItem item:cart.getItems()){
                FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/BasketItemCard.fxml"));Parent row=loader.load();
                loader.<BasketItemCardController>getController().setData(item,this::setQuantity);
                ((Button)row.lookup("#addButton")).setDisable(!menuAvailable || item.getQuantity()==Integer.MAX_VALUE);orderItemsVBox.getChildren().add(row);
            }
        }catch(IOException error){message("Unable to display your basket. Return to the home screen and try again.");}
        long quantity=cart.getItems().stream().mapToLong(Cart.CartItem::getQuantity).sum();
        basketCount.setText(quantity+(quantity==1?" item":" items"));
        boolean same=restaurant!=null&&(cart.isEmpty()||restaurant.getId().equals(cart.getRestaurantId()));
        basketRestaurant.setText(restaurant==null?"":same?restaurant.getName():"Basket from another restaurant");
        totalAmountLabel.setText(CustomerBrowseDisplay.money(cart.getTotalAmount()));shown(emptyBasket,cart.isEmpty());
        BigDecimal remaining=minimum().subtract(cart.getTotalAmount());
        minimumHint.setText(!menuAvailable?"Check or refresh the menu before continuing. Your basket has been kept.":!same?"Add a dish to start a basket for this restaurant.":cart.isEmpty()?"Minimum food order: "+CustomerBrowseDisplay.money(minimum()):remaining.signum()>0?"Add "+CustomerBrowseDisplay.money(remaining)+" to reach the minimum order.":"Minimum order reached. You're ready to continue.");
        orderButton.setDisable(checkoutBusy||!menuAvailable||!same||cart.isEmpty()||remaining.signum()>0);
        cancelButton.setDisable(checkoutBusy||cart.isEmpty());
        menuViewController.refreshQuantities();updateOffer();
    }
    private void setQuantity(MenuItem item,int quantity){
        if(checkoutBusy||disposed)return;
        if(!menuAvailable && quantity>cart.getItems().stream().filter(row->row.getMenuItem().getId().equals(item.getId())).mapToInt(Cart.CartItem::getQuantity).sum())return;
        cart.updateQuantity(item.getId(),quantity);shown(statusLabel,false);refreshOrderSummary();
    }
    private void updateOffer(){
        if(pricingSettings==null){freeDeliveryOfferLabel.setText("Delivery prices and offers are checked at checkout.");return;}
        if(!pricingSettings.freeDeliveryEnabled()){freeDeliveryOfferLabel.setText("Have a restaurant promo code? Apply it at checkout.");return;}
        BigDecimal threshold=pricingSettings.freeDeliveryThreshold(),remaining=threshold.subtract(cart.getTotalAmount());
        freeDeliveryOfferLabel.setText("Free standard delivery on food orders of "+CustomerBrowseDisplay.money(threshold)+" or more. "+(remaining.signum()>0?"Add "+CustomerBrowseDisplay.money(remaining)+" more to qualify. ":"Your basket qualifies! ")+"Peak and Express surcharges still apply.");
    }
    @FXML private void clearBasketAction(){
        if(checkoutBusy||cart.isEmpty())return;
        CustomerBrowseDialogs.confirm(cancelButton,"ClearBasketDialog","Clear your basket?","All dishes will be removed from your basket. You can add them again from the menu.","Clear basket",()->{cart.clearCart();shown(statusLabel,false);refreshOrderSummary();});
    }
    @FXML private void backAction(){if(!checkoutBusy)onBack.run();}
    @FXML private void placeOrderAction(){
        if(checkoutBusy||disposed||orderButton.isDisabled()||restaurant==null)return;
        if(orderService==null||onCheckout==null){message("Checkout is unavailable. Return to the home screen and try again.");return;}
        BigDecimal total=cart.getTotalAmount();Restaurant requested=restaurant;long version=++checkoutRevision;
        setCheckoutBusy(true);shown(statusLabel,false);
        UiTasks.run(()->{orderService.validateMinimumOrderValue(requested.getId(),total);return true;},ignored->{
            if(!currentCheckout(version))return;setCheckoutBusy(false);
            if(!requested.getId().equals(cart.getRestaurantId())||total.compareTo(cart.getTotalAmount())!=0){refreshOrderSummary();message("Your basket changed. Review it before continuing.");return;}
            try{onCheckout.accept(requested);}catch(RuntimeException error){message("Unable to open checkout. Your basket has been kept. Please try again.");}
        },error->{if(!currentCheckout(version))return;setCheckoutBusy(false);message(error instanceof OrderValidationException?error.getMessage():"Unable to check your order. Your basket has been kept. Please try again.");});
    }
    private boolean currentCheckout(long version){return !disposed&&version==checkoutRevision&&CustomerBrowseDisplay.sameSession(user);}
    private void setCheckoutBusy(boolean value){checkoutBusy=value;menuOrderPage.setDisable(value);orderButton.setText(value?"Checking your basket...":"Continue to checkout");refreshOrderSummary();}
    private void message(String text){statusLabel.setText(text);shown(statusLabel,true);}
}
