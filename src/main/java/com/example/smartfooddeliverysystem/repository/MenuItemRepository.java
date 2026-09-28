package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;

import java.util.List;
import java.util.Optional;

public interface MenuItemRepository {

    MenuItem save(MenuItem menuItem);

    Optional<MenuItem> findById(Long id);

    List<MenuItem> findByRestaurantId(Long restaurantId);

    void update(MenuItem menuItem);

    void setAvailable(Long id, boolean available);

    void softDelete(Long id);

    List<MenuItem> findAvailableByRestaurantId(Long restaurantId);

}