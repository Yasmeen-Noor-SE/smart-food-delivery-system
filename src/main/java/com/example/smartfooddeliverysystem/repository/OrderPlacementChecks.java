package com.example.smartfooddeliverysystem.repository;
import java.util.ConcurrentModificationException;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

final class OrderPlacementChecks {
    void validate(Connection connection, Order order) throws SQLException {
        validatePricingForPlacement(connection, order);
        validateCatalogForPlacement(connection, order);
    }

    private void validatePricingForPlacement(Connection connection, Order order) throws SQLException {
        var revision=order.getPricing().revision();
        if(revision==null)return;
        String message="Pricing or promotion changed while placing your order. Review the updated bill and try again.";
        try(PreparedStatement statement=connection.prepareStatement("SELECT version FROM pricing_settings WHERE id=1 FOR SHARE")) {
            try(ResultSet row=statement.executeQuery()) {
                if(!row.next() || row.getLong("version")!=revision.settingsVersion())
                    throw new ConcurrentModificationException(message);
            }
        }
        if(revision.promotionId()!=null) {
            try(PreparedStatement statement=connection.prepareStatement("SELECT version FROM promotions WHERE id=? AND restaurant_id=? AND code=? AND active FOR SHARE")) {
                statement.setLong(1,revision.promotionId());statement.setLong(2,order.getRestaurantId());statement.setString(3,order.getPricing().promoCode());
                try(ResultSet row=statement.executeQuery()) {
                    if(!row.next() || row.getLong("version")!=revision.promotionVersion())
                        throw new ConcurrentModificationException(message);
                }
            }
        }
    }

    private void validateCatalogForPlacement(Connection connection, Order order) throws SQLException {
        String restaurantSql="SELECT status,is_open,latitude,longitude,delivery_zone_radius_km,minimum_order_value FROM restaurants WHERE id=? FOR SHARE";
        try (PreparedStatement statement=connection.prepareStatement(restaurantSql)) {
            statement.setLong(1,order.getRestaurantId());
            try (ResultSet row=statement.executeQuery()) {
                if (!row.next() || !"APPROVED".equals(row.getString("status")) || !row.getBoolean("is_open"))
                    throw new ConcurrentModificationException("This restaurant is no longer accepting orders. Your basket has been kept.");
                double distance=com.example.smartfooddeliverysystem.model.delivery.GeoDistance.kilometers(row.getDouble("latitude"),row.getDouble("longitude"),order.getDeliveryLatitude(),order.getDeliveryLongitude());
                if (distance>row.getDouble("delivery_zone_radius_km"))
                    throw new ConcurrentModificationException("The delivery zone changed. Please review your delivery location.");
                if (order.getFoodSubtotal().compareTo(row.getBigDecimal("minimum_order_value"))<0)
                    throw new ConcurrentModificationException("The minimum order value changed. Please review your basket.");
            }
        }
        String itemSql="SELECT price,is_available,is_active FROM menu_items WHERE id=? AND restaurant_id=? FOR SHARE";
        try (PreparedStatement statement=connection.prepareStatement(itemSql)) {
            for (OrderItem item:order.getItems().stream().sorted(java.util.Comparator.comparing(OrderItem::getMenuItemId)).collect(java.util.stream.Collectors.toList())) {
                if (item.getQuantity()<=0) throw new IllegalArgumentException("Item quantity must be greater than zero");
                statement.setLong(1,item.getMenuItemId());statement.setLong(2,order.getRestaurantId());
                try (ResultSet row=statement.executeQuery()) {
                    if (!row.next() || !row.getBoolean("is_available") || !row.getBoolean("is_active"))
                        throw new ConcurrentModificationException("A menu item is no longer available. Refresh the menu and review your basket.");
                    if (item.getUnitPrice().compareTo(row.getBigDecimal("price"))!=0)
                        throw new ConcurrentModificationException("A menu price changed. Please review the updated total before ordering.");
                }
            }
        }
    }

}
