package com.example.smartfooddeliverysystem;

import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import com.example.smartfooddeliverysystem.repository.storage.SupabaseFileStorageService;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

//public class HelloApplication extends Application {
//    @Override
//    public void start(Stage stage) throws IOException {
//        SceneManager.setStage(stage);
//        SceneManager.loadView("Login");
//    }
//}

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        SceneManager.setStage(stage);
        SceneManager.loadView("CustomerMain");
    }
}
