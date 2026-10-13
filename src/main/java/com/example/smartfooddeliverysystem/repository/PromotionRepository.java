package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import java.util.*;
public interface PromotionRepository {
    List<Promotion> findByRestaurant(Long restaurantId);
    Optional<Promotion> findByCode(String code);
    Promotion save(Promotion promotion,Long managerId);
}
