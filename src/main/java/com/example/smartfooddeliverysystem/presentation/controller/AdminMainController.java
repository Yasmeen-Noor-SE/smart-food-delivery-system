package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import java.util.logging.Logger;
import java.util.logging.Level;

import java.io.IOException;

public class AdminMainController {

    private static final Logger LOGGER =
            Logger.getLogger(AdminMainController.class.getName());
    private final SceneManager sceneManager;
    private final User admin;

    public AdminMainController(SceneManager sceneManager, User admin) {
        this.sceneManager = sceneManager;
        this.admin = admin;
    }

    @FXML
    private Button driversBtn;

    @FXML
    private BorderPane contentPane;

    @FXML
    private Button pendingApplications;
    @FXML private Button adminPricingNav;
    @FXML private Button settingsNav;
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

    private void select(Button active) {
        for(Button b:new Button[]{pendingApplications,driversBtn,adminPricingNav,settingsNav}) {
            b.getStyleClass().remove("sidebar-btn-active");if(b==active)b.getStyleClass().add("sidebar-btn-active");
        }
    }
    @FXML private void settingsAction() {
        if (!UserSession.getInstance().isCurrentUser(admin)) return;
        try {
            FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/AdminSettingsPage.fxml"));
            javafx.scene.Parent page=loader.load();
            loader.<AdminSettingsPageController>getController().initializeData(
                com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().settings(),
                com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().delivery(),
                admin);
            contentPane.setCenter(page);select(settingsNav);
        }catch(IOException e){throw new java.io.UncheckedIOException("Unable to open settings",e);}
    }
    @FXML private void pricingAction() {
        if (!UserSession.getInstance().isCurrentUser(admin)) return;
        try {
            FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/AdminPricingPage.fxml"));
            javafx.scene.Parent page=loader.load();
            loader.<AdminPricingPageController>getController().initializeData(
                com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().settings(), admin);
            contentPane.setCenter(page);select(adminPricingNav);
        }catch(IOException e){throw new java.io.UncheckedIOException("Unable to open pricing settings",e);}
    }

    @FXML
    public void initialize() {
        loadPendingApplications();
    }

    @FXML
    void pendingApplicationsAction(ActionEvent event) {
        loadPendingApplications();
    }

    private void loadPendingApplications() {
        if (!UserSession.getInstance().isCurrentUser(admin)) return;
        select(pendingApplications);
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/views/PendingApplications.fxml")
            );
            loader.setControllerFactory(type -> type.cast(new PendingApplicationsController(admin)));
            contentPane.setCenter(loader.load());
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to load pending applications.");
        }
    }

    @FXML
    void loadDrivers(ActionEvent event) {
        if (!UserSession.getInstance().isCurrentUser(admin)) return;
        select(driversBtn);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DriversAdminPage.fxml"));
            javafx.scene.Parent page = loader.load();
            DriverAdminPageController controller = loader.getController();
            var delivery=com.example.smartfooddeliverysystem.presentation.AppServices.getInstance().delivery();
            controller.initializeData(delivery, admin);
            contentPane.setCenter(page);
        } catch (IOException error) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                    "Unable to open the drivers page. Please try again.");
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }
}
