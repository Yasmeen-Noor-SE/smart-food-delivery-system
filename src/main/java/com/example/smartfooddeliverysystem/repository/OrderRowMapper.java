package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.repository.connection.JdbcSupport;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

final class OrderRowMapper {
    OrderItem mapItem(ResultSet rows) throws SQLException {
        return new OrderItem(rows.getLong("id"), rows.getLong("order_id"), rows.getLong("menu_item_id"),
                rows.getString("item_name"), rows.getBigDecimal("unit_price"), rows.getInt("quantity"));
    }

    Order mapOrder(ResultSet rs, List<OrderItem> items) throws SQLException {
        OrderPriceBreakdown pricing = new OrderPriceBreakdown(rs.getBigDecimal("food_subtotal"),
                rs.getBigDecimal("delivery_fee"), (Double) rs.getObject("delivery_distance_km"),
                rs.getBigDecimal("food_discount"),rs.getBigDecimal("free_delivery_saving"),
                rs.getBigDecimal("peak_surcharge"),rs.getBigDecimal("express_surcharge"),
                com.example.smartfooddeliverysystem.model.order.Order.OrderType.valueOf(rs.getString("delivery_type")),
                rs.getString("promo_code"),true,null);
        if (pricing.totalAmount().compareTo(rs.getBigDecimal("total_amount")) != 0) {
            throw new SQLException("Stored order total does not match its price breakdown");
        }
        return com.example.smartfooddeliverysystem.model.order.Order.restore(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                rs.getLong("restaurant_id"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getString("delivery_address"),
                rs.getDouble("delivery_latitude"),
                rs.getDouble("delivery_longitude"),
                pricing,
                JdbcSupport.readInstant(rs, "created_at"),
                items,
                (Long) rs.getObject("driver_id"),
                com.example.smartfooddeliverysystem.model.order.Order.OrderType.valueOf(rs.getString("order_type")),
                JdbcSupport.readInstant(rs,"scheduled_for"),JdbcSupport.readInstant(rs,"preparation_release_at"),
                (Double)rs.getObject("assigned_trip_distance_km"),JdbcSupport.readInstant(rs,"confirmation_open_at")
        );
    }
}
