package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.repository.*;
public class DeliveryDispatchService {
    private final DeliveryAssignmentRepository assignments;
    private final DeliverySettingsRepository settings;
    public DeliveryDispatchService(DeliveryAssignmentRepository assignments,DeliverySettingsRepository settings){
        this.assignments=java.util.Objects.requireNonNull(assignments);this.settings=java.util.Objects.requireNonNull(settings);
    }
    public int processWaitingOrders(){
        var strategy=settings.getStrategy().createStrategy();int count=0;
        while(assignments.assignNext(strategy,null).isPresent())count++;
        return count;
    }
}
