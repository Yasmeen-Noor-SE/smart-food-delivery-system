package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.presentation.SceneManager;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {

    @FXML
    private TextField email;

    @FXML
    private Hyperlink forgotPassword;

    @FXML
    private Button login;

    @FXML
    private PasswordField password;

    @FXML
    private Hyperlink signUp;

    @FXML
    void forgotPasswordAction(ActionEvent event) {

    }

    @FXML
    void loginAction(ActionEvent event) {

    }

    @FXML
    void signUpAction(ActionEvent event) {
        SceneManager.loadView("SignUp");
    }

}
