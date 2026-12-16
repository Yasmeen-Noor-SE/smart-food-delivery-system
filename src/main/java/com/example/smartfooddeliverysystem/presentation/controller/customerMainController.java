package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.NotificationRepository;
import com.example.smartfooddeliverysystem.service.NotificationService;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import java.util.logging.Logger;
import java.util.logging.Level;

import java.io.IOException;

public class customerMainController {

    private static final Logger LOGGER =
            Logger.getLogger(customerMainController.class.getName());
    private final SceneManager sceneManager;

    public customerMainController(SceneManager sceneManager, User customer) {
        this.sceneManager = sceneManager;
        this.notificationsCustomer = customer;
    }

    private final com.example.smartfooddeliverysystem.service.OrderService orderService =
            new com.example.smartfooddeliverysystem.service.OrderService(
                    com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().orders(),
                    new com.example.smartfooddeliverysystem.repository.RestaurantRepository(),
                    new com.example.smartfooddeliverysystem.repository.MenuItemRepository());

    @FXML
    private BorderPane mainBorderPane;

    @FXML
    private Button HomeScreenCustomer;

    @FXML
    private Button myOrdersBtn;

    @FXML private Button notificationsBtn;
    @FXML private Label notificationsUnreadBadge;
    private Parent notificationsView;
    private CustomerNotificationsController notificationsController;
    private NotificationService notificationService = new NotificationService(new NotificationRepository());
    private User notificationsCustomer;
    private boolean badgeBusy;
    private long badgeVersion;
    private Window observedWindow;
    private final Timeline notificationPolling = new Timeline(new KeyFrame(Duration.seconds(10), event -> refreshNotificationsBadge()));
    private final ChangeListener<Boolean> showingListener = (observable, oldValue, showing) -> updatePolling();
    private final ChangeListener<Window> windowListener = (observable, oldWindow, newWindow) -> observeWindow(newWindow);

    @FXML private void logoutAction() {
        try {
            sceneManager.logout();
            notificationPolling.stop();
            badgeVersion++;
            observeWindow(null);
        } catch (IOException error) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Unable to open the login screen. Please try logging out again.");
            alert.setHeaderText("Log out failed");
            alert.initOwner(mainBorderPane.getScene().getWindow());
            alert.showAndWait();
        }
    }

    @FXML
    public void initialize() {
        loadRestaurantsView();
        initializeNotificationPolling();
    }

    protected void initializeNotificationPolling() {
        notificationPolling.setCycleCount(Timeline.INDEFINITE);
        mainBorderPane.sceneProperty().addListener((observable, oldScene, newScene) -> {
            badgeVersion++;
            if (oldScene != null) oldScene.windowProperty().removeListener(windowListener);
            if (newScene != null) newScene.windowProperty().addListener(windowListener);
            observeWindow(newScene == null ? null : newScene.getWindow());
        });
        observeWindow(mainBorderPane.getScene() == null ? null : mainBorderPane.getScene().getWindow());
    }

    @FXML
    void handleHomeScreenAction(ActionEvent event) {
        loadRestaurantsView();
    }

    private void loadRestaurantsView() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/Restaurants.fxml"));
            Parent restaurantsView = loader.load();
            RestuarentsController controller = loader.getController();
            controller.setOnRestaurantSelected(this::loadMenuView);
            mainBorderPane.setCenter(restaurantsView);
            selectNavigation(HomeScreenCustomer);
            refreshNotificationsBadge();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to load restaurants.");
        }
    }

    private Restaurant basketRestaurant;

    private void loadMenuView(Restaurant selectedRestaurant) {
        var cart=com.example.smartfooddeliverysystem.presentation.UserSession.getInstance().getCart();
        if(!cart.isEmpty()&&!selectedRestaurant.getId().equals(cart.getRestaurantId())) {
            String previous=basketRestaurant!=null&&basketRestaurant.getId().equals(cart.getRestaurantId())?basketRestaurant.getName():"another restaurant";
            com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.confirm(mainBorderPane,"BrowseConfirmationDialog","Start a new basket?",
                    "Your basket contains dishes from "+previous+". Starting an order from "+selectedRestaurant.getName()+" will clear the current basket.",
                    "Clear & continue",()->openMenuView(selectedRestaurant,true));
        } else openMenuView(selectedRestaurant,false);
    }

    private void openMenuView(Restaurant selectedRestaurant,boolean clearBasket) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerMenuOrder.fxml"));
            Parent orderView = loader.load();

            CustomerMenuOrderController controller = loader.getController();
            controller.setOrderService(orderService);
            controller.setOnCheckout(this::loadCheckoutView);
            controller.setOnBack(this::loadRestaurantsView);
            if(clearBasket)com.example.smartfooddeliverysystem.presentation.UserSession.getInstance().getCart().clear();
            controller.initializeData(selectedRestaurant);

            mainBorderPane.setCenter(orderView);
            basketRestaurant=selectedRestaurant;
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to load menu.");
        }
    }

    private void loadCheckoutView(Restaurant restaurant) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerCheckout.fxml"));
            Parent checkoutView = loader.load();
            CustomerCheckoutController controller = loader.getController();
            controller.initializeData(restaurant, orderService, () -> loadMenuView(restaurant), ()->showOrders(null));
            controller.setOnOrderPlaced(order->showOrders(order.getId()));
            mainBorderPane.setCenter(checkoutView);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load checkout", e);
        }
    }

    public void showMyOrders(ActionEvent actionEvent) {
        showOrders(null);
    }

    private void showOrders(Long orderId) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerOrders.fxml"));
            Parent customerOrdersView = loader.load();

            CustomerOrdersController controller = loader.getController();
            if (controller != null) {
                controller.setPaymentService(com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().payments());
                controller.setOrderService(orderService);
                if (orderId != null) controller.selectOrder(orderId);
            }

            mainBorderPane.setCenter(customerOrdersView);
            selectNavigation(myOrdersBtn);
            refreshNotificationsBadge();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to load orders.");
        }
    }
    @FXML
    public void showNotifications(ActionEvent event) {
        User current = UserSession.getInstance().findCurrentUser().orElse(null);
        if (current == null) return;
        try {
            if (notificationsView == null || notificationsCustomer != current) {
                badgeVersion++;
                notificationsCustomer = current;
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerNotifications.fxml"));
                notificationsView = loader.load();
                notificationsController = loader.getController();
                notificationsController.initializeData(notificationService, current, id -> showOrders(id));
                notificationsController.setOnUnreadCountChanged(count -> {
                    badgeVersion++;
                    updateNotificationsBadge(count);
                });
            }
            mainBorderPane.setCenter(notificationsView);
            selectNavigation(notificationsBtn);
            notificationsController.refresh();
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load customer notifications", e);
        }
    }

    private void updateNotificationsBadge(long count) {
        notificationsUnreadBadge.setText(count > 99 ? "99+" : Long.toString(count));
        notificationsUnreadBadge.setVisible(count > 0);
        notificationsUnreadBadge.setManaged(count > 0);
        notificationsBtn.setAccessibleText("Notifications, " + count + " unread");
        if (notificationsController != null) notificationsController.updateUnreadCount(count);
    }


    public void setNotificationService(NotificationService service) { notificationService = java.util.Objects.requireNonNull(service); }

    private boolean currentNotificationSession() {
        return UserSession.getInstance().isCurrentUser(notificationsCustomer);
    }

    private void refreshNotificationsBadge() {
        if (!currentNotificationSession()) { notificationPolling.stop(); return; }
        if (badgeBusy || (notificationsController != null && notificationsController.isBusy())) return;
        badgeBusy = true;
        long version = ++badgeVersion;
        User customer = notificationsCustomer;
        UiTasks.run(() -> notificationService.countUnread(customer), count -> {
            badgeBusy = false;
            if (version == badgeVersion && currentNotificationSession()) updateNotificationsBadge(count);
        }, error -> {
            badgeBusy = false;
        });
    }

    private void observeWindow(Window window) {
        if (observedWindow != null) observedWindow.showingProperty().removeListener(showingListener);
        observedWindow = window;
        if (window != null) window.showingProperty().addListener(showingListener);
        updatePolling();
    }

    private void updatePolling() {
        if (observedWindow != null && observedWindow.isShowing() && currentNotificationSession()) {
            notificationPolling.play();
            refreshNotificationsBadge();
        } else { notificationPolling.stop(); badgeVersion++; }
    }

    private void selectNavigation(Button selected) {
        for (Button button : new Button[]{HomeScreenCustomer, myOrdersBtn, notificationsBtn}) {
            button.getStyleClass().remove("sidebar-btn-active");
            if (button == selected) button.getStyleClass().add("sidebar-btn-active");
        }
    }
}
