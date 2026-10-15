package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import javafx.fxml.FXML;
import javafx.scene.control.RadioButton;

public class AssignmentSettingsController {
    @FXML private RadioButton nearestStrategy,fastestStrategy;
    public void display(AssignmentStrategyType type){nearestStrategy.setSelected(type==AssignmentStrategyType.NEAREST);fastestStrategy.setSelected(type==AssignmentStrategyType.FASTEST);}
    public AssignmentStrategyType value(){return fastestStrategy.isSelected()?AssignmentStrategyType.FASTEST:AssignmentStrategyType.NEAREST;}
}
