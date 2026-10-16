package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.payment.Payment;
import javafx.scene.control.Label;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Supplier;

public final class PaymentDisplay {
    private PaymentDisplay(){}
    public static String money(BigDecimal amount){return "$"+amount.toPlainString();}
    public record Snapshot(Map<Long,Payment> values,boolean available){
        public Snapshot{values=Map.copyOf(values);}
        public static Snapshot unavailable(){return new Snapshot(Map.of(),false);}
    }
    public static Snapshot load(Supplier<List<Payment>> query){
        try{
            Map<Long,Payment> values=new HashMap<>();for(Payment value:query.get())values.put(value.orderId(),value);
            return new Snapshot(values,true);
        }catch(RuntimeException error){return Snapshot.unavailable();}
    }
    public static void badge(Label label,Payment payment,boolean available){
        label.getStyleClass().removeAll("payment-unpaid","payment-paid","payment-unknown");
        String style="payment-unknown",text="Payment unavailable";
        if(available){
            if(payment==null)text="Payment not recorded";
            else switch(payment.status()){
                case UNPAID:style="payment-unpaid";text="Cash · Unpaid";break;
                case PAID:style="payment-paid";text="Cash · Paid";break;
                case CANCELLED:text="Cash · Cancelled";break;
            }
        }
        label.setText(text);label.getStyleClass().add(style);
    }
}
