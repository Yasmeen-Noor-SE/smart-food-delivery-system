package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.controller.AdminMainController;
import com.example.smartfooddeliverysystem.presentation.controller.LoginController;
import com.example.smartfooddeliverysystem.presentation.controller.ManagerApplicationStatusController;
import com.example.smartfooddeliverysystem.presentation.controller.SignUpController;
import com.example.smartfooddeliverysystem.presentation.controller.customerMainController;
import com.example.smartfooddeliverysystem.presentation.controller.managerMainController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.function.Function;

public final class SceneManager {

    private final Stage primaryStage;

    public SceneManager(Stage stage) {
        primaryStage = Objects.requireNonNull(stage, "stage");
    }

    public void logout() throws IOException {
        Parent login = loadRoot("Login", new LoginController(this));
        UserSession.getInstance().clear();
        show(login);
    }

    public void loadView(String fxmlFileName) {
        try {
            Parent root = switch (fxmlFileName) {
                case "Login" -> loadRoot("Login", new LoginController(this));
                case "SignUp" -> loadRoot("SignUp", new SignUpController(this));
                case "customerMain" -> loadSignedInView(fxmlFileName, user -> new customerMainController(this, user));
                case "adminMain" -> loadSignedInView(fxmlFileName, user -> new AdminMainController(this, user));
                case "ManagerApplicationStatus" ->
                        loadSignedInView(fxmlFileName, user -> new ManagerApplicationStatusController(this, user));
                case "managerMain" -> loadSignedInView(fxmlFileName, user -> new managerMainController(this, user));
                default -> loadRoot(fxmlFileName, null);
            };
            show(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load view: " + fxmlFileName, e);
        }
    }

    private Parent loadSignedInView(String view, Function<User, Object> controllerFactory) throws IOException {
        User user = UserSession.getInstance().findCurrentUser().orElse(null);
        if (user == null) {
            return loadRoot("Login", new LoginController(this));
        }
        return loadRoot(view, controllerFactory.apply(user));
    }

    private Parent loadRoot(String view, Object controller) throws IOException {
        FXMLLoader loader = new FXMLLoader(SceneManager.class.getResource("/views/" + view + ".fxml"));
        if (controller != null) {
            loader.setControllerFactory(type -> type.cast(controller));
        }
        return loader.load();
    }

    private void show(Parent root) {
        Scene scene = primaryStage.getScene();
        if (scene == null) {
            primaryStage.setScene(new Scene(root));
        } else {
            scene.setRoot(root);
        }
        primaryStage.show();
    }
}
