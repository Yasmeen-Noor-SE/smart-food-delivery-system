package com.example.smartfooddeliverysystem.presentation.util;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;

public final class PricingDisplay {
    private PricingDisplay(){}
    public static String adjustments(OrderPriceBreakdown p){
        return "Delivery: "+(p.deliveryType()==com.example.smartfooddeliverysystem.model.delivery.DeliveryType.EXPRESS?"Express":"Standard")
            +"\nFood discount"+(p.promoCode()==null?"":" ("+p.promoCode()+")")+": −$"+p.foodDiscount().toPlainString()
            +"\nFree delivery saving: −$"+p.freeDeliverySaving().toPlainString()
            +"\nPeak surcharge: +$"+p.peakSurcharge().toPlainString()
            +"\nExpress surcharge: +$"+p.expressSurcharge().toPlainString();
    }
}
