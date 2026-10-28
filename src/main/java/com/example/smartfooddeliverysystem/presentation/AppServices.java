package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.*;
import com.example.smartfooddeliverysystem.repository.connection.DatabaseConnectionManager;
import com.example.smartfooddeliverysystem.service.notification.OrderEventPublisher;

public final class AppServices {
    private static AppServices instance;
    private final OrderEventPublisher orderEvents = NotificationService.orderEvents();
    private final OrderRepository orders = new OrderRepository(orderEvents);
    private final RestaurantRepository restaurants = new RestaurantRepository();
    private final SettingsRepository settings = new SettingsRepository();
    private final ApplicationTime time = ApplicationTime.system();
    private DeliveryService delivery;
    private PaymentService payments;
    private SettingsService settingsService;
    private PromotionService promotions;

    private AppServices() { }

    public static synchronized AppServices getInstance() {
        if (instance == null) instance = new AppServices();
        return instance;
    }

    public OrderRepository orders() { return orders; }

    public synchronized DeliveryService delivery() {
        if (delivery == null)
            delivery = new DeliveryService(new DriverRepository(), new OrderService(orders, restaurants, new MenuItemRepository()),
                    orders, restaurants, new DeliveryRepository(DatabaseConnectionManager.getInstance().getDataSource(), orderEvents, time), settings, payments());
        return delivery;
    }

    public synchronized PaymentService payments() {
        if (payments == null) payments = new PaymentService(new PaymentRepository(orderEvents), orders, restaurants, time);
        return payments;
    }

    public synchronized SettingsService settings() {
        if (settingsService == null) settingsService = new SettingsService(settings);
        return settingsService;
    }

    public synchronized PromotionService promotions() {
        if (promotions == null) promotions = new PromotionService(new PromotionRepository(), restaurants, time);
        return promotions;
    }
}
