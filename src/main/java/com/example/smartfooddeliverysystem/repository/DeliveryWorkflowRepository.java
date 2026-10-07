package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.delivery.WaitingDelivery;
import java.util.List;
public interface DeliveryWorkflowRepository {
    List<WaitingDelivery> findWaitingOrders();
    boolean recordPickup(Long orderId, Long managerId);
    boolean completeDelivery(Long orderId, Long managerId);
}
