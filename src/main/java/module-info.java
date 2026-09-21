module com.example.smartfooddeliverysystem {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.smartfooddeliverysystem to javafx.fxml;
    exports com.example.smartfooddeliverysystem;
}