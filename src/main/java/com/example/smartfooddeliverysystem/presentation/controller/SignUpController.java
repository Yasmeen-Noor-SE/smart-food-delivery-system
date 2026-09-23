package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.SceneManager;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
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

    }

    @FXML
    void uploadProofAction(ActionEvent event) {

    }

}
