module com.example.smartfooddeliverysystem {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;


    opens com.example.smartfooddeliverysystem to javafx.fxml;
    opens com.example.smartfooddeliverysystem.presentation.controller to javafx.fxml;
    exports com.example.smartfooddeliverysystem;

}