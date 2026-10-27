package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import java.io.File;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Logger;

public class MenuService {
    private static final Logger LOG = Logger.getLogger(MenuService.class.getName());
    private final MenuItemRepository menuItemRepository;
    private final FileStorageService fileStorageService;
    private final RestaurantRepository restaurants;

    public MenuService(MenuItemRepository items, FileStorageService storage) {
        this(items, storage, new RestaurantRepository());
    }

    public MenuService(MenuItemRepository items, FileStorageService storage, RestaurantRepository restaurants) {
        this.menuItemRepository = Objects.requireNonNull(items);
        this.fileStorageService = Objects.requireNonNull(storage);
        this.restaurants = Objects.requireNonNull(restaurants);
    }

    public List<MenuItem> getMenuForRestaurant(User manager, Long restaurantId) {
        requireOwner(manager, restaurantId);
        return menuItemRepository.findByRestaurantId(restaurantId);
    }

    public List<MenuItem> getAvailableMenuForRestaurant(Long restaurantId) {
        Restaurant restaurant = restaurants.findById(restaurantId).orElseThrow(() ->
                new IllegalStateException("This restaurant is no longer available. Return to the home screen to choose another restaurant."));
        if (restaurant.getStatus() != RestaurantStatus.APPROVED || !restaurant.isOpen())
            throw new IllegalStateException("This restaurant is not accepting orders right now. Your basket has been kept. Refresh later or choose another restaurant.");
        return menuItemRepository.findAvailableByRestaurantId(restaurantId).stream()
                .filter(item -> item.isActive() && item.isAvailable()).toList();
    }

    public MenuItem addMenuItem(User manager, Long restaurantId, String name, String description,
            BigDecimal price, File imageFile) {
        return addMenuItem(manager, restaurantId, name, description, price, imageFile, true);
    }

    public MenuItem addMenuItem(User manager, Long restaurantId, String name, String description,
            BigDecimal price, File imageFile, boolean available) {
        name = validate(name, price);
        requireOwner(manager, restaurantId);
        String imageUrl = upload(imageFile);
        try {
            return menuItemRepository.save(new MenuItem(null, restaurantId, name, description, price,
                    imageUrl, available, true, null));
        } catch (RuntimeException failure) {
            cleanupUnusedImage(imageUrl);
            throw failure;
        }
    }

    public void updateMenuItem(User manager, Long itemId, String name, String description,
            BigDecimal price, File imageFile) {
        updateItem(manager, itemId, name, description, price, imageFile, null);
    }

    public void updateMenuItem(User manager, Long itemId, String name, String description,
            BigDecimal price, File imageFile, boolean available) {
        updateItem(manager, itemId, name, description, price, imageFile, available);
    }

    private void updateItem(User manager, Long itemId, String name, String description,
            BigDecimal price, File imageFile, Boolean available) {
        name = validate(name, price);
        MenuItem existing = requireItemOwner(manager, itemId);
        String imageUrl = imageFile == null ? existing.getImageUrl() : upload(imageFile);
        try {
            menuItemRepository.update(new MenuItem(existing.getId(), existing.getRestaurantId(), name,
                    description, price, imageUrl, available == null ? existing.isAvailable() : available,
                    existing.isActive(), existing.getCreatedAt()));
        } catch (RuntimeException failure) {
            if (imageFile != null) cleanupUnusedImage(imageUrl);
            throw failure;
        }
        if (imageFile != null && !Objects.equals(imageUrl, existing.getImageUrl()))
            cleanupUnusedImage(existing.getImageUrl());
    }

    public void setItemAvailability(User manager, Long itemId, boolean available) {
        requireItemOwner(manager, itemId);
        menuItemRepository.setAvailable(itemId, available);
    }

    public void deleteMenuItem(User manager, Long itemId) {
        requireItemOwner(manager, itemId);
        menuItemRepository.softDelete(itemId);
    }

    private MenuItem requireItemOwner(User manager, Long itemId) {
        MenuItem item = menuItemRepository.findById(itemId).filter(MenuItem::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Menu item not found"));
        requireOwner(manager, item.getRestaurantId());
        return item;
    }

    private void requireOwner(User manager, Long restaurantId) {
        if (manager == null || manager.getId() == null || manager.getId() <= 0
                || !manager.isActive() || manager.getRole() != Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required");
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new IllegalStateException("Restaurant not found"));
        if (!manager.getId().equals(restaurant.getManagerId()))
            throw new IllegalArgumentException("You cannot manage another restaurant's menu");
        if (restaurant.getStatus() != RestaurantStatus.APPROVED)
            throw new IllegalStateException("Your restaurant must be approved before managing its menu.");
    }

    private String upload(File image) {
        return image == null ? null : fileStorageService.uploadFile(image,
                "menu-items/" + UUID.randomUUID() + "-" + image.getName());
    }

    private void cleanupUnusedImage(String url) {
        if (url == null || url.isBlank()) return;
        try {
            if (!menuItemRepository.isImageInUse(url) && !fileStorageService.deleteFile(url))
                LOG.warning("An unused menu photo could not be removed.");
        } catch (RuntimeException cleanupFailure) {
            LOG.warning("Menu photo cleanup could not be confirmed; the photo was kept.");
        }
    }

    private String validate(String name, BigDecimal price) {
        if (name == null || name.isBlank() || name.trim().length() > 255)
            throw new IllegalArgumentException("Enter an item name with at most 255 characters.");
        if (price == null || price.signum() <= 0 || price.scale() > 2
                || price.compareTo(new BigDecimal("99999999.99")) > 0)
            throw new IllegalArgumentException("Enter a positive price with up to 2 decimal places.");
        return name.trim();
    }
}
