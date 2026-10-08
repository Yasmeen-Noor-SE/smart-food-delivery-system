package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.RestaurantOnboardingService;

import javafx.concurrent.Worker;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Optional;

import javafx.scene.control.ScrollPane;

public class PendingApplicationsController {

    @FXML private VBox ApplicationCardContainer;
    @FXML private VBox detailsContainer;
    @FXML private Label RestNameTop;
    @FXML private Label managerFirstName;
    @FXML private Label managerLastName;
    @FXML private Label managerEmail;
    @FXML private Label managerPhone;
    @FXML private Label restNameDetails;
    @FXML private Label restLocation;
    @FXML private WebView locationView;
    @FXML private Hyperlink businessProofLink;
    @FXML private Button approveBtn;
    @FXML private Button rejectBtn;
    @FXML private ScrollPane detailsScrollPane;

    private Label placeholderLabel;

    private final RestaurantOnboardingService onboardingService =
            new RestaurantOnboardingService(new RestaurantRepositoryPostgres(), new UserRepositoryPostgres());

    private Restaurant selectedRestaurant;
    private WebEngine mapEngine;
    private boolean mapReady = false;

    @FXML
    public void initialize() {
        approveBtn.setDisable(true);
        rejectBtn.setDisable(true);

        placeholderLabel = new Label("Application details will show here");
        placeholderLabel.setStyle("-fx-font-size: 16; -fx-text-fill: #0b3f73; -fx-padding: 40; font-family: Cambria, Georgia, \"Times New Roman\", Times, serif;");

        showPlaceholder();

        setupMapViewer();
        loadApplications();
    }

    private void setupMapViewer() {
        mapEngine = locationView.getEngine();
        URL mapUrl = getClass().getResource("/com/example/smartfooddeliverysystem/map/map-viewer.html");
        mapEngine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {
                mapReady = true;
                if (selectedRestaurant != null) {
                    showLocationOnMap(selectedRestaurant);
                }
            }
        });
        mapEngine.load(mapUrl.toExternalForm());
    }

    private void loadApplications() {
        ApplicationCardContainer.getChildren().clear();
        List<Restaurant> pending = onboardingService.getPendingApplications();

        for (Restaurant restaurant : pending) {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ApplicationCard.fxml"));
                Parent card = loader.load();

                ApplicationCardController cardController = loader.getController();
                cardController.setRestaurant(restaurant);
                cardController.setOnCardClicked(this::showDetails);

                ApplicationCardContainer.getChildren().add(card);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void showDetails(Restaurant restaurant) {
        selectedRestaurant = restaurant;

        detailsScrollPane.setContent(detailsContainer);
        RestNameTop.setText(restaurant.getName());
        restNameDetails.setText(restaurant.getName());

        String locationText = (restaurant.getCity() != null ? restaurant.getCity() : "Unknown city")
                + ", " + (restaurant.getStreet() != null ? restaurant.getStreet() : "");
        restLocation.setText(locationText);

        Optional<User> managerOpt = onboardingService.getManagerForRestaurant(restaurant);
        if (managerOpt.isPresent()) {
            User manager = managerOpt.get();
            String[] nameParts = manager.getFullName().split(" ", 2);
            managerFirstName.setText(nameParts[0]);
            managerLastName.setText(nameParts.length > 1 ? nameParts[1] : "");
            managerEmail.setText(manager.getEmail());
            managerPhone.setText(manager.getPhoneNumber());
        }

        businessProofLink.setVisited(false);

        if (mapReady) {
            showLocationOnMap(restaurant);
        }

        approveBtn.setDisable(false);
        rejectBtn.setDisable(false);
    }

    private void showLocationOnMap(Restaurant restaurant) {
        mapEngine.executeScript(
                "showLocation(" + restaurant.getLatitude() + ", " + restaurant.getLongitude() + ")"
        );
    }

    @FXML
    void businessProofAction(ActionEvent event) {
        if (selectedRestaurant == null || selectedRestaurant.getProofUrl() == null) {
            return;
        }
        try {
            Desktop.getDesktop().browse(new URI(selectedRestaurant.getProofUrl()));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    void approveAction(ActionEvent event) {
        if (selectedRestaurant == null) return;
        onboardingService.approveApplication(selectedRestaurant.getId());
        loadApplications();
        clearDetails();
    }

    @FXML
    void rejectAction(ActionEvent event) {
        if (selectedRestaurant == null) return;
        onboardingService.rejectApplication(selectedRestaurant.getId());
        loadApplications();
        clearDetails();
    }

    private void clearDetails() {
        selectedRestaurant = null;
        approveBtn.setDisable(true);
        rejectBtn.setDisable(true);
        showPlaceholder();
    }

    private void showPlaceholder() {
        detailsScrollPane.setContent(placeholderLabel);
    }
}