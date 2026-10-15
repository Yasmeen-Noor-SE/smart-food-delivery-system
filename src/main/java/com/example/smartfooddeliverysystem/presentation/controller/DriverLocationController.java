package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import java.util.function.BiConsumer;

public class DriverLocationController {
    @FXML private WebView locationMap;
    @FXML private TextField latitudeField,longitudeField;
    @FXML private Label dialogStatus;
    @FXML private Button submitButton;
    private final JavaBridge bridge=new JavaBridge();
    private BiConsumer<Double,Double> selected;
    private boolean ready;
    @FXML private void initialize(){
        locationMap.getEngine().getLoadWorker().stateProperty().addListener((o,a,state)->{
            if(state==Worker.State.SUCCEEDED){
                ((JSObject)locationMap.getEngine().executeScript("window")).setMember("javaBridge",bridge);ready=true;showSaved();
            }else if(state==Worker.State.FAILED)dialogStatus.setText("Map could not load. You can enter coordinates directly.");
        });
        locationMap.getEngine().load(getClass().getResource("/com/example/smartfooddeliverysystem/map/map-picker.html").toExternalForm());
    }
    public void initializeData(Double latitude,Double longitude,BiConsumer<Double,Double> selected){
        this.selected=selected;latitudeField.setText(latitude==null?"":latitude.toString());longitudeField.setText(longitude==null?"":longitude.toString());showSaved();
    }
    private void showSaved(){if(ready && !latitudeField.getText().isBlank() && !longitudeField.getText().isBlank()){
        try{double lat=Double.parseDouble(latitudeField.getText()),lng=Double.parseDouble(longitudeField.getText());locationMap.getEngine().executeScript("window.setSelectedLocation("+lat+","+lng+")");}
        catch(RuntimeException e){dialogStatus.setText("Map unavailable. Saved coordinates are kept.");}
    }}
    public class JavaBridge {public void onLocationPicked(double lat,double lng){Platform.runLater(()->{latitudeField.setText(""+lat);longitudeField.setText(""+lng);});}}
    @FXML private void submitAction(){
        try{
            double lat=Double.parseDouble(latitudeField.getText().trim()),lng=Double.parseDouble(longitudeField.getText().trim());
            if(!Double.isFinite(lat)||!Double.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)throw new IllegalArgumentException();
            selected.accept(lat,lng);closeAction();
        }catch(RuntimeException e){dialogStatus.setText("Enter valid latitude (−90 to 90) and longitude (−180 to 180).");}
    }
    @FXML private void closeAction(){ModalDialogs.close(submitButton);}
}
