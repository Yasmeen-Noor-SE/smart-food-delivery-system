package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;

import java.io.File;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final FileStorageService fileStorageService;
    private final com.example.smartfooddeliverysystem.repository.RestaurantRepository restaurants;

    public MenuService(MenuItemRepository menuItemRepository, FileStorageService fileStorageService) {
        this(menuItemRepository,fileStorageService,new com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres());
    }

    public MenuService(MenuItemRepository menuItemRepository, FileStorageService fileStorageService, com.example.smartfooddeliverysystem.repository.RestaurantRepository restaurants) {
        this.restaurants = restaurants;
        this.menuItemRepository = menuItemRepository;
        this.fileStorageService = fileStorageService;
    }

    public List<MenuItem> getMenuForRestaurant(Long restaurantId) {
        requireApproved(restaurantId);
        return menuItemRepository.findByRestaurantId(restaurantId);
    }

    public List<MenuItem> getAvailableMenuForRestaurant(Long restaurantId) {
        var restaurant = restaurants.findById(restaurantId).orElseThrow(() ->
                new com.example.smartfooddeliverysystem.service.exception.RestaurantUnavailableException("This restaurant is no longer available. Return to the home screen to choose another restaurant."));
        if (restaurant.getStatus() != com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED || !restaurant.isOpen())
            throw new com.example.smartfooddeliverysystem.service.exception.RestaurantUnavailableException("This restaurant is not accepting orders right now. Your basket has been kept. Refresh later or choose another restaurant.");
        return menuItemRepository.findAvailableByRestaurantId(restaurantId).stream()
                .filter(item -> item.isActive() && item.isAvailable())
                .collect(java.util.stream.Collectors.toList());
    }

    public MenuItem addMenuItem(Long restaurantId, String name, String description,
                                BigDecimal price, File imageFile) {
        return addMenuItem(restaurantId, name, description, price, imageFile, true);
    }

    public MenuItem addMenuItem(Long restaurantId, String name, String description,
                                BigDecimal price, File imageFile, boolean available) {
        validate(name, price);

        requireApproved(restaurantId);
        String imageUrl = null;
        if (imageFile != null) {
            String destination = "menu-items/" + System.currentTimeMillis() + "-" + imageFile.getName();
            imageUrl = fileStorageService.uploadFile(imageFile, destination);
        }

        MenuItem newItem = new MenuItem(
                null, restaurantId, name, description, price, imageUrl,
                available,
                true,
                null
        );

        return menuItemRepository.save(newItem);
    }

    public void updateMenuItem(Long itemId, String name, String description,
                               BigDecimal price, File newImageFile) {
        updateItem(itemId, name, description, price, newImageFile, null);
    }

    public void updateMenuItem(Long itemId, String name, String description,
                               BigDecimal price, File newImageFile, boolean available) {
        updateItem(itemId, name, description, price, newImageFile, available);
    }

    private void updateItem(Long itemId, String name, String description,
                            BigDecimal price, File newImageFile, Boolean available) {
        validate(name, price);

        Optional<MenuItem> existingOpt = menuItemRepository.findById(itemId);
        if (existingOpt.isEmpty() || !existingOpt.get().isActive()) {
            throw new IllegalArgumentException("Menu item not found");
        }
        MenuItem existing = existingOpt.get();
        requireApproved(existing.getRestaurantId());

        String imageUrl = existing.getImageUrl();
        if (newImageFile != null) {
            String destination = "menu-items/" + System.currentTimeMillis() + "-" + newImageFile.getName();
            imageUrl = fileStorageService.uploadFile(newImageFile, destination);
        }

        MenuItem updated = new MenuItem(
                existing.getId(), existing.getRestaurantId(), name, description, price, imageUrl,
                available == null ? existing.isAvailable() : available, existing.isActive(), existing.getCreatedAt()
        );

        menuItemRepository.update(updated);
    }

    public void setItemAvailability(Long itemId, boolean available) {
        requireItemApproved(itemId);
        menuItemRepository.setAvailable(itemId, available);
    }

    public void deleteMenuItem(Long itemId) {
        requireItemApproved(itemId);
        menuItemRepository.softDelete(itemId);
    }

    private void requireItemApproved(Long itemId) {
        MenuItem item=menuItemRepository.findById(itemId).orElseThrow(()->new IllegalArgumentException("Menu item not found"));
        requireApproved(item.getRestaurantId());
    }
    private void requireApproved(Long restaurantId) {
        var restaurant=restaurants.findById(restaurantId).orElseThrow(()->new IllegalStateException("Restaurant not found"));
        if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED)
            throw new IllegalStateException("Your restaurant must be approved before managing its menu.");
    }

    private void validate(String name, BigDecimal price) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Enter an item name.");
        if (price == null || price.signum() <= 0 || price.scale() > 2
                || price.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("Enter a positive price with up to 2 decimal places.");
        }
    }
}
