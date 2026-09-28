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

    public MenuService(MenuItemRepository menuItemRepository, FileStorageService fileStorageService) {
        this.menuItemRepository = menuItemRepository;
        this.fileStorageService = fileStorageService;
    }

    public List<MenuItem> getMenuForRestaurant(Long restaurantId) {
        return menuItemRepository.findByRestaurantId(restaurantId);
    }

    public MenuItem addMenuItem(Long restaurantId, String name, String description,
                                BigDecimal price, File imageFile) {

        String imageUrl = null;
        if (imageFile != null) {
            String destination = "menu-items/" + System.currentTimeMillis() + "-" + imageFile.getName();
            imageUrl = fileStorageService.uploadFile(imageFile, destination);
        }

        MenuItem newItem = new MenuItem(
                null, restaurantId, name, description, price, imageUrl,
                true,  // available by default
                true,  // active
                null   // createdAt — DB generates it
        );

        return menuItemRepository.save(newItem);
    }

    public void updateMenuItem(Long itemId, String name, String description,
                               BigDecimal price, File newImageFile) {

        Optional<MenuItem> existingOpt = menuItemRepository.findById(itemId);
        if (existingOpt.isEmpty()) {
            throw new IllegalArgumentException("Menu item not found");
        }
        MenuItem existing = existingOpt.get();

        String imageUrl = existing.getImageUrl();
        if (newImageFile != null) {
            String destination = "menu-items/" + System.currentTimeMillis() + "-" + newImageFile.getName();
            imageUrl = fileStorageService.uploadFile(newImageFile, destination);
        }

        MenuItem updated = new MenuItem(
                existing.getId(), existing.getRestaurantId(), name, description, price, imageUrl,
                existing.isAvailable(), existing.isActive(), existing.getCreatedAt()
        );

        menuItemRepository.update(updated);
    }

    public void setItemAvailability(Long itemId, boolean available) {
        menuItemRepository.setAvailable(itemId, available);
    }

    public void deleteMenuItem(Long itemId) {
        menuItemRepository.softDelete(itemId);
    }
}