package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.payment.Payment;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository {
    Optional<Payment> findByOrderId(Long orderId);
    List<Payment> findByCustomerId(Long customerId);
    List<Payment> findByRestaurantId(Long restaurantId);
    Payment collectCashAndCompleteDelivery(Long orderId,Long managerId,BigDecimal cashReceived);
}
