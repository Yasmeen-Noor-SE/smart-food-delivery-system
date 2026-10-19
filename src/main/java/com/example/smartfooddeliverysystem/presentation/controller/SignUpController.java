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

    @FXML private TextField restCity,restStreet;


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
    @FXML private javafx.scene.layout.StackPane signUpPage;
    @FXML private javafx.scene.layout.VBox signupCard;
    @FXML private Label customerValidationLabel,managerValidationLabel;

    @FXML
    public void initialize() {
        signupCard.prefHeightProperty().bind(Bindings.createDoubleBinding(
                ()->Math.max(300,Math.min(applyTabPane.getSelectionModel().getSelectedIndex()==1?780:620,signUpPage.getHeight()-48)),
                signUpPage.heightProperty(),applyTabPane.getSelectionModel().selectedIndexProperty()));
        signupCard.maxHeightProperty().bind(signupCard.prefHeightProperty());
        applyTabPane.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->{
            signupCard.setMaxWidth(b.intValue()==1?930:640);
            if(b.intValue()==1)Platform.runLater(this::resizeMap);
        });

        BooleanBinding fieldsEmpty = Bindings.isEmpty(customerFirstName.textProperty())
                .or(Bindings.isEmpty(customerLastName.textProperty()))
                .or(Bindings.isEmpty(customerEmail.textProperty()))
                .or(Bindings.isEmpty(customerPassword.textProperty()))
                .or(Bindings.isEmpty(customerConfrimPassword.textProperty()))
                .or(Bindings.isEmpty(customerPhone.textProperty()));


        BooleanBinding passwordsMismatch = Bindings.notEqual(
                customerPassword.textProperty(),
                customerConfrimPassword.textProperty()
        );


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
                .or(Bindings.isEmpty(restName.textProperty()))
                .or(Bindings.createBooleanBinding(
                        ()->restCity.getText().isBlank()||restStreet.getText().isBlank(),
                        restCity.textProperty(),restStreet.textProperty()));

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

        customerValidationLabel.textProperty().bind(Bindings.when(passwordsMismatch.and(customerConfrimPassword.textProperty().isNotEmpty())).then("The passwords do not match.").otherwise(""));
        customerValidationLabel.visibleProperty().bind(customerValidationLabel.textProperty().isNotEmpty());
        customerValidationLabel.managedProperty().bind(customerValidationLabel.visibleProperty());
        managerValidationLabel.textProperty().bind(Bindings.when(managerPasswordsMismatch.and(managerConfirm.textProperty().isNotEmpty())).then("The passwords do not match.").otherwise(""));
        managerValidationLabel.visibleProperty().bind(managerValidationLabel.textProperty().isNotEmpty());
        managerValidationLabel.managedProperty().bind(managerValidationLabel.visibleProperty());
        setupMap();

    }

    private void resizeMap() {
        if(InteractiveMapHolder.getEngine().getLoadWorker().getState()==Worker.State.SUCCEEDED)
            InteractiveMapHolder.getEngine().executeScript("if (typeof map !== 'undefined') map.invalidateSize();");
    }

    protected void setupMap() {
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
        if (restCity.getText().isBlank() || restStreet.getText().isBlank()) {
            showAlert(Alert.AlertType.ERROR, "Address Required", "Please enter the restaurant's city and street address.");
            return;
        }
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
                    restStreet.getText().trim(),
                    restCity.getText().trim(),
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
        com.example.smartfooddeliverysystem.presentation.util.AuthenticationDialogs.show(signUpPage,type,title,content);
    }

}
