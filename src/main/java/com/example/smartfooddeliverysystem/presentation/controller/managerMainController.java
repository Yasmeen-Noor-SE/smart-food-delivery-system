package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;
import java.io.UncheckedIOException;

public class managerMainController {
    private final SceneManager sceneManager;
    private final User manager;

    public managerMainController(SceneManager sceneManager, User manager) {
        this.sceneManager = sceneManager;
        this.manager = manager;
    }

    @FXML
    private Button OrdersPage;

    @FXML
    private BorderPane contentPane;

    @FXML
    private Button restaurantMenu;
    @FXML private Button managerPricingNav;
    @FXML private void logoutAction() {
        try {
            sceneManager.logout();
        } catch (IOException error) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Unable to open the login screen. Please try logging out again.");
            alert.setHeaderText("Log out failed");
            alert.initOwner(contentPane.getScene().getWindow());
            alert.showAndWait();
        }
    }

    private boolean approved;

    private void select(Button active) {
        for(Button b:new Button[]{restaurantMenu,OrdersPage,managerPricingNav}) {
            b.getStyleClass().remove("sidebar-btn-active");if(b==active)b.getStyleClass().add("sidebar-btn-active");
        }
    }
    @FXML private void promotionsAction() {
        if (!approved || !UserSession.getInstance().isCurrentUser(manager)) return;
        try {
            FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/ManagerPromotionsPage.fxml"));
            javafx.scene.Parent page=loader.load();
            loader.<ManagerPromotionsPageController>getController().initializeData(
                com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().promotions(), manager);
            contentPane.setCenter(page);select(managerPricingNav);
        }catch(IOException e){throw new UncheckedIOException("Unable to open promotions",e);}
    }

    @FXML
    public void initialize() {
        checkAccess();
    }

    private void checkAccess() {
        if (!UserSession.getInstance().isCurrentUser(manager)) return;
        for(Button button:new Button[]{restaurantMenu,OrdersPage,managerPricingNav})button.setDisable(true);
        contentPane.setCenter(new javafx.scene.control.Label("Checking restaurant approval…"));
        com.example.smartfooddeliverysystem.presentation.util.UiTasks.run(
            ()->new com.example.smartfooddeliverysystem.service.RestaurantService(new com.example.smartfooddeliverysystem.repository.RestaurantRepository()).application(manager),restaurant->{
                if (!isVisibleManagerSession()) return;
                if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED){
                    sceneManager.loadView("ManagerApplicationStatus");return;
                }
                approved=true;for(Button button:new Button[]{restaurantMenu,OrdersPage,managerPricingNav})button.setDisable(false);loadMenuItems();
            },error->{
                if (!isVisibleManagerSession()) return;
                javafx.scene.control.Button retry=new javafx.scene.control.Button("Could not check approval. Retry");
                retry.setOnAction(event->checkAccess());contentPane.setCenter(retry);
            });
    }

    private boolean isVisibleManagerSession() {
        var scene = contentPane.getScene();
        return UserSession.getInstance().isCurrentUser(manager)
                && scene != null && scene.getWindow() != null && scene.getWindow().isShowing();
    }

    @FXML
    void restaurantAction(ActionEvent event) {
        loadMenuItems();
    }

    private void loadMenuItems() {
        if (!approved || !UserSession.getInstance().isCurrentUser(manager)) return;
        select(restaurantMenu);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItems.fxml"));
            loader.setControllerFactory(type -> type.cast(new MenuItemsController(manager)));
            contentPane.setCenter(loader.load());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load the menu view", e);
        }
    }

    @FXML
    void OrdersPageAction(ActionEvent event) {
        if (!approved || !UserSession.getInstance().isCurrentUser(manager)) return;
        select(OrdersPage);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ManagerOrdersPage.fxml"));
            javafx.scene.Parent view = loader.load();
            ManagerOrdersPageController controller = loader.getController();
            controller.setPaymentService(com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().payments());
            controller.initializeData(new com.example.smartfooddeliverysystem.service.OrderService(
                    com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().orders(),
                    new com.example.smartfooddeliverysystem.repository.RestaurantRepository(),
                    new com.example.smartfooddeliverysystem.repository.MenuItemRepository()),
                    manager,
                    com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().delivery());
            contentPane.setCenter(view);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load orders", e);
        }
    }
}
