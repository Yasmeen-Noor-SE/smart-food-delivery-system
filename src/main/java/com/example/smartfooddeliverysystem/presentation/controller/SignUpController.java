package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import com.example.smartfooddeliverysystem.repository.storage.SupabaseFileStorageService;
import com.example.smartfooddeliverysystem.service.AuthService;
import com.example.smartfooddeliverysystem.service.AuthenticationException;

import com.example.smartfooddeliverysystem.service.RestaurantOnboardingService;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.web.WebView;

import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import netscape.javascript.JSObject;

import javafx.application.Platform;

import java.net.URL;

import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.File;

public class SignUpController {

    @FXML
    private WebView InteractiveMapHolder;

    @FXML
    private Button apply;

    @FXML
    private PasswordField customerConfrimPassword;

    @FXML
    private TextField customerEmail;

    @FXML
    private TextField customerFirstName;

    @FXML
    private TextField customerLastName;

    @FXML
    private PasswordField customerPassword;

    @FXML
    private TextField customerPhone;

    @FXML
    private Hyperlink customerPloicy;

    @FXML
    private CheckBox customerPolicyCheck;

    @FXML
    private Label locationInfo;

    @FXML
    private Hyperlink login;

    @FXML
    private Hyperlink login2;

    @FXML
    private PasswordField managerConfirm;

    @FXML
    private TextField managerEmail;

    @FXML
    private TextField managerFirstName;

    @FXML
    private TextField managerLastName;

    @FXML
    private PasswordField managerPassword;

    @FXML
    private Label proofInfo;

    @FXML
    private TextField restName;

    @FXML
    private TextField restPhone;

    @FXML
    private Hyperlink restPolicy;

    @FXML
    private CheckBox restPolicyCheck;

    @FXML
    private Button signUp;

    @FXML
    private Button uploadProof;

    @FXML
    private TextField managerPhone;

    @FXML
    private TabPane applyTabPane;

    private Double selectedLatitude;
    private Double selectedLongitude;

    private File selectedProofFile;

    private final BooleanProperty locationSelected = new SimpleBooleanProperty(false);
    private final BooleanProperty proofSelected = new SimpleBooleanProperty(false);

    private final RestaurantOnboardingService onboardingService =
            new RestaurantOnboardingService(new RestaurantRepositoryPostgres(), new UserRepositoryPostgres());

    private final FileStorageService fileStorageService = new SupabaseFileStorageService();



    private final AuthService authService = new AuthService(new UserRepositoryPostgres());
    private JavaBridge javaBridge;

    @FXML
    public void initialize() {
        // Check if customer fields are empty
        BooleanBinding fieldsEmpty = Bindings.isEmpty(customerFirstName.textProperty())
                .or(Bindings.isEmpty(customerLastName.textProperty()))
                .or(Bindings.isEmpty(customerEmail.textProperty()))
                .or(Bindings.isEmpty(customerPassword.textProperty()))
                .or(Bindings.isEmpty(customerConfrimPassword.textProperty()))
                .or(Bindings.isEmpty(customerPhone.textProperty()));

        // Check if passwords match
        BooleanBinding passwordsMismatch = Bindings.notEqual(
                customerPassword.textProperty(),
                customerConfrimPassword.textProperty()
        );

        // Keep sign-up button disabled until fields are filled, passwords match, and policy is agreed to
        signUp.disableProperty().bind(
                fieldsEmpty
                        .or(passwordsMismatch)
                        .or(customerPolicyCheck.selectedProperty().not())
        );

        BooleanBinding managerFieldsEmpty = Bindings.isEmpty(managerFirstName.textProperty())
                .or(Bindings.isEmpty(managerLastName.textProperty()))
                .or(Bindings.isEmpty(managerEmail.textProperty()))
                .or(Bindings.isEmpty(managerPassword.textProperty()))
                .or(Bindings.isEmpty(managerConfirm.textProperty()))
                .or(Bindings.isEmpty(managerPhone.textProperty()))
                .or(Bindings.isEmpty(restName.textProperty()));

        BooleanBinding managerPasswordsMismatch = Bindings.notEqual(
                managerPassword.textProperty(),
                managerConfirm.textProperty()
        );

        apply.disableProperty().bind(
                managerFieldsEmpty
                        .or(managerPasswordsMismatch)
                        .or(restPolicyCheck.selectedProperty().not())
        );

        apply.disableProperty().bind(
                managerFieldsEmpty
                        .or(managerPasswordsMismatch)
                        .or(restPolicyCheck.selectedProperty().not())
                        .or(locationSelected.not())
                        .or(proofSelected.not())
        );

        setupMap();

    }

    private void setupMap() {
        WebEngine webEngine = InteractiveMapHolder.getEngine();

        URL mapUrl = getClass().getResource("/com/example/smartfooddeliverysystem/map/map-picker.html");

        if (mapUrl == null) {
            System.out.println("map.html not found!");
            return;
        }

        webEngine.getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {

                JSObject window = (JSObject) webEngine.executeScript("window");

                this.javaBridge = new JavaBridge();
                window.setMember("javaBridge", this.javaBridge);

                System.out.println("Map loaded successfully.");
            }
        });

        webEngine.load(mapUrl.toExternalForm());
    }

    public class JavaBridge {

        public void onLocationPicked(double latitude, double longitude) {
            Platform.runLater(() -> {
                selectedLatitude = latitude;
                selectedLongitude = longitude;

                if (locationInfo != null) {
                    locationInfo.setText(
                            String.format("Location: %.6f, %.6f", latitude, longitude)
                    );
                }
                locationSelected.set(true);
            });
        }
    }




    @FXML
    void applyAction(ActionEvent event) {
        if (selectedLatitude == null || selectedLongitude == null) {
            showAlert(Alert.AlertType.ERROR, "Location Required", "Please select your restaurant's location on the map.");
            return;
        }

        if (selectedProofFile == null) {
            showAlert(Alert.AlertType.ERROR, "Proof Required", "Please upload a business proof document.");
            return;
        }

        String fullName = managerFirstName.getText().trim() + " " + managerLastName.getText().trim();

        try {
            String proofDestination = "proofs/" + System.currentTimeMillis() + "-" + selectedProofFile.getName();
            String proofUrl = fileStorageService.uploadFile(selectedProofFile, proofDestination);

            onboardingService.applyAsManager(
                    managerEmail.getText().trim().toLowerCase(),
                    managerPassword.getText(),
                    fullName,
                    managerPhone.getText().trim(),
                    restName.getText().trim(),
                    null,  // street — not collected via text input
                    null,  // city — same
                    selectedLatitude,
                    selectedLongitude,
                    proofUrl
            );

            showAlert(Alert.AlertType.INFORMATION, "Application Submitted",
                    "Your restaurant application has been submitted. An admin will review it soon.");
            SceneManager.loadView("Login");

        } catch (AuthenticationException e) {
            showAlert(Alert.AlertType.ERROR, "Application Failed", e.getMessage());
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.ERROR, "Upload Failed", "Could not upload your proof document. Please try again.");
        }
    }

    @FXML
    void customerPolicyAction(ActionEvent event) {

    }

    @FXML
    void login2Action(ActionEvent event) {
        SceneManager.loadView("Login");
    }

    @FXML
    void loginAction(ActionEvent event) {
        SceneManager.loadView("Login");
    }

    @FXML
    void restPolicyAction(ActionEvent event) {

    }

    @FXML
    void signUpAction(ActionEvent event) {
        String fullName = customerFirstName.getText().trim() + " " + customerLastName.getText().trim();

        try {
            authService.signUpCustomer(
                    customerEmail.getText().trim(),
                    customerPassword.getText(),
                    fullName,
                    customerPhone.getText().trim(),
                    ""
            );

            showAlert(Alert.AlertType.INFORMATION, "Registration Successful", "Account created successfully! Please log in.");
            SceneManager.loadView("Login");

        } catch (AuthenticationException e) {
            showAlert(Alert.AlertType.ERROR, "Registration Failed", e.getMessage());
        }
    }

    @FXML
    void uploadProofAction(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Business Proof Document");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("PDF or Image", "*.pdf", "*.png", "*.jpg", "*.jpeg")
        );

        Stage stage = (Stage) uploadProof.getScene().getWindow();
        File file = fileChooser.showOpenDialog(stage);

        if (file != null) {
            selectedProofFile = file;
            proofInfo.setText(file.getName());
            proofSelected.set(true);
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