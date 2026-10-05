package com.example.smartfooddeliverysystem.repository;
public interface DeliveryAssignmentRepository {
    boolean tryAssign(Long orderId, Long driverId, long driverVersion);
}
