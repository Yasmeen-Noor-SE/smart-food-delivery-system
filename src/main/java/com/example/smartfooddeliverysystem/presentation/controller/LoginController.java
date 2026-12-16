package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.service.*;
import javafx.beans.binding.Bindings;
import javafx.beans.property.*;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class LoginController {
    @FXML private TextField email;
    @FXML private PasswordField password;
    @FXML private Button login;
    @FXML private Hyperlink signUp;
    private final AuthService authService;
    private final SceneManager sceneManager;
    private final BooleanProperty busy = new SimpleBooleanProperty();
    private boolean active = true;
    public LoginController(SceneManager sceneManager) {
        this(sceneManager, new AuthService(new UserRepository()));
    }

    public LoginController(SceneManager sceneManager, AuthService service) {
        this.sceneManager = sceneManager;
        this.authService = service;
    }
    @FXML public void initialize() {
        login.disableProperty().bind(Bindings.createBooleanBinding(() -> email.getText().isBlank() || password.getText().isEmpty(), email.textProperty(), password.textProperty()).or(busy));
        email.disableProperty().bind(busy);password.disableProperty().bind(busy);signUp.disableProperty().bind(busy);
        login.textProperty().bind(Bindings.when(busy).then("Logging in…").otherwise("Log in"));
        login.sceneProperty().addListener((o, previous, scene) -> { if (previous != null && scene == null) active = false; });
    }
    @FXML void loginAction(ActionEvent event) {
        if (busy.get() || !active || login.isDisabled()) return;
        String address = email.getText().trim(), secret = password.getText();
        busy.set(true);
        UiTasks.run(() -> authService.login(address, secret), user -> {
            if (!current()) return;
            busy.set(false);
            UserSession.getInstance().setCurrentUser(user);
            try {
                navigate(switch (user.getRole()) {
                    case CUSTOMER -> "customerMain";
                    case MANAGER -> "ManagerApplicationStatus";
                    case ADMIN -> "adminMain";
                });
            } catch (RuntimeException error) {
                UserSession.getInstance().clear();showAlert(Alert.AlertType.ERROR, "Login Failed", "Could not open your workspace. Please try again.");
            }
        }, error -> {
            if (!current()) return;
            busy.set(false);
            showAlert(Alert.AlertType.ERROR, "Login Failed", error instanceof SecurityException ? error.getMessage() : "Could not log in. Check your connection and try again.");
        });
    }
    private boolean current() { return active && login.getScene() != null && login.getScene().getWindow() != null && login.getScene().getWindow().isShowing(); }
    @FXML void signUpAction(ActionEvent event) { if (!busy.get()) { active = false; navigate("SignUp"); } }
    protected void navigate(String view) { sceneManager.loadView(view); }
    protected void showAlert(Alert.AlertType type, String title, String content) {
        com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.feedback(login, type, title, content);
    }
}
