package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.AuthService;
import com.example.smartfooddeliverysystem.service.AuthenticationException;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.web.WebView;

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

    private final AuthService authService = new AuthService(new UserRepositoryPostgres());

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
    }

    @FXML
    void applyAction(ActionEvent event) {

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

    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

}