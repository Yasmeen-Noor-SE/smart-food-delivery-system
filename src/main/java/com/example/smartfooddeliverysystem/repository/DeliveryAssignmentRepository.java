package com.example.smartfooddeliverysystem.repository;
public interface DeliveryAssignmentRepository {
    boolean tryAssign(Long orderId, Long driverId, long driverVersion);
    default java.util.Optional<com.example.smartfooddeliverysystem.model.delivery.DriverAssignment> assignNext(
            com.example.smartfooddeliverysystem.model.delivery.DriverSelectionStrategy strategy,Long requestedOrderId){
        throw new UnsupportedOperationException("Atomic dispatch is not implemented");
    }
}
