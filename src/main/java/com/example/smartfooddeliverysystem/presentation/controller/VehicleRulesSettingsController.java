package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.*;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import java.util.*;

public class VehicleRulesSettingsController {
    @FXML private TextField limit11,limit12,limit13,limit21,limit22,limit23,limit31,limit32,limit33,limit41,limit42,limit43;
    private Map<VehicleType,DriverTypeRules> saved;
    private TextField[][] fields(){return new TextField[][]{{limit11,limit12,limit13},{limit21,limit22,limit23},{limit31,limit32,limit33},{limit41,limit42,limit43}};}
    public void display(Map<VehicleType,DriverTypeRules> values){
        saved=values;int i=0;
        for(VehicleType type:VehicleType.values()){
            DriverTypeRules rule=values.get(type);TextField[] row=fields()[i++];
            row[0].setText(rule.maxDeliveryKm()==null?"":rule.maxDeliveryKm().toString());row[1].setText(rule.maxTripKm()==null?"":rule.maxTripKm().toString());row[2].setText(""+rule.maxItemUnits());
        }
    }
    public Map<VehicleType,DriverTypeRules> value(){
        if(saved==null)throw new IllegalStateException("Reload settings first");
        Map<VehicleType,DriverTypeRules> result=new EnumMap<>(VehicleType.class);int i=0;
        for(VehicleType type:VehicleType.values()){
            TextField[] row=fields()[i++];
            result.put(type,new DriverTypeRules(type,optional(row[0]),optional(row[1]),Integer.parseInt(row[2].getText().trim()),saved.get(type).version()));
        }
        return Map.copyOf(result);
    }
    private Double optional(TextField field){return field.getText().isBlank()?null:Double.valueOf(field.getText().trim());}
}
