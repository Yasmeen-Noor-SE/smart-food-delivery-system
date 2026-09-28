package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.AuthService;
import com.example.smartfooddeliverysystem.service.AuthenticationException;

import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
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

    private final AuthService authService = new AuthService(new UserRepositoryPostgres());

    @FXML
    public void initialize() {
        // Keeps login button disabled until both email and password are provided
        login.disableProperty().bind(
                Bindings.isEmpty(email.textProperty())
                        .or(Bindings.isEmpty(password.textProperty()))
        );
    }

    @FXML
    void forgotPasswordAction(ActionEvent event) {

    }

    @FXML
    void loginAction(ActionEvent event) {
        try {
            User user = authService.login(email.getText().trim(), password.getText().trim());
            UserSession.setCurrentUser(user);
            switch (user.getRole()) {
                case CUSTOMER -> SceneManager.loadView("customerMain");
                case MANAGER -> SceneManager.loadView("managerMain");
                case ADMIN -> SceneManager.loadView("adminMain");
            }
        } catch (AuthenticationException e) {
            showAlert(Alert.AlertType.ERROR, "Login Failed", e.getMessage());
        }
    }

    @FXML
    void signUpAction(ActionEvent event) {
        SceneManager.loadView("SignUp");
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}