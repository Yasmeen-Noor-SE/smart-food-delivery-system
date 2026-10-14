package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.*;

/** Composition root: SQL implementations are assembled here, outside screen controllers. */
public final class DeliveryServices {
    private DeliveryServices() { }
    public static DeliveryWorkflowService createWorkflow() {
        DriverRepository drivers=new DriverRepositoryPostgres();
        OrderRepository orders=new OrderRepositoryPostgres();
        RestaurantRepository restaurants=new RestaurantRepositoryPostgres();
        DeliveryWorkflowRepository workflow=new DeliveryWorkflowRepositoryPostgres();
        DeliverySettingsRepository settings=new DeliverySettingsRepositoryPostgres();
        DeliveryDispatchService dispatch=new DeliveryDispatchService(drivers,workflow,new DeliveryAssignmentRepositoryPostgres(),settings,orders);
        return new DeliveryWorkflowService(new DriverService(drivers),drivers,
                new OrderService(orders,restaurants,new MenuItemRepositoryPostgres()),orders,restaurants,workflow,settings,dispatch);
    }
}
