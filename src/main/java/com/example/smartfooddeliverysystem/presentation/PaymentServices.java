package com.example.smartfooddeliverysystem.presentation;

import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.*;

public final class PaymentServices {
    private PaymentServices(){}
    public static PaymentService create(){
        return new PaymentService(new PaymentRepositoryPostgres(),new OrderRepositoryPostgres(),new RestaurantRepositoryPostgres(),ApplicationTime.system());
    }
}
