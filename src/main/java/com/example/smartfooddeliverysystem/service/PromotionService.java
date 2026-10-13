package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import java.math.BigDecimal;
import java.util.*;

public final class PromotionService {
    private final PromotionRepository promotions;
    private final RestaurantRepository restaurants;
    private final ApplicationTime time;
    public PromotionService(PromotionRepository promotions,RestaurantRepository restaurants,ApplicationTime time) {
        this.promotions=Objects.requireNonNull(promotions);this.restaurants=Objects.requireNonNull(restaurants);this.time=Objects.requireNonNull(time);
    }
    public Long restaurantId(User manager) {
        if(manager==null || manager.getId()==null || !manager.isActive() || manager.getRole()!=Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required");
        return restaurants.findByManagerId(manager.getId()).orElseThrow(()->new IllegalArgumentException("No restaurant is linked to your account")).getId();
    }
    public List<Promotion> list(User manager){return promotions.findByRestaurant(restaurantId(manager));}
    public Promotion save(User manager,Promotion promotion) {
        if(!restaurantId(manager).equals(promotion.restaurantId()))throw new IllegalArgumentException("You cannot edit another restaurant's promotions");
        if(promotion.expiresOn().isBefore(time.today()))throw new IllegalArgumentException("Choose an expiry date today or later");
        return promotions.save(promotion,manager.getId());
    }
    public Promotion setActive(User manager,Promotion p,boolean active) {
        if(!restaurantId(manager).equals(p.restaurantId()))throw new IllegalArgumentException("You cannot edit another restaurant's promotions");
        if(active && p.expiresOn().isBefore(time.today()))throw new IllegalArgumentException("Extend the expiry date before activating this code");
        return promotions.save(new Promotion(p.id(),p.restaurantId(),p.code(),p.percentage(),p.minimumSubtotal(),p.maximumDiscount(),p.expiresOn(),active,p.version()),manager.getId());
    }
    public Promotion redeem(String code,Long restaurantId,BigDecimal subtotal) {
        Promotion p=promotions.findByCode(Promotion.normalize(code)).orElseThrow(()->new OrderValidationException("Promo code was not found"));
        if(!p.restaurantId().equals(restaurantId))throw new OrderValidationException("This code belongs to another restaurant");
        if(!p.active())throw new OrderValidationException("This promo code is inactive");
        if(p.expiresOn().isBefore(time.today()))throw new OrderValidationException("This promo code has expired");
        if(subtotal.compareTo(p.minimumSubtotal())<0)throw new OrderValidationException("This code requires a food subtotal of $"+p.minimumSubtotal().toPlainString());
        return p;
    }
    public java.time.LocalDate today(){return time.today();}
}
